/*
 * Keeps the sockets EOS opens below FD_SETSIZE on macOS.
 *
 * EOS waits on its WebRTC sockets with select(), which fails for any descriptor at or over FD_SETSIZE. The network
 * thread then exits, and every later call that waits on it hangs. A modded game can have more files open than that, so
 * EosLowDescriptors.java holds low descriptors from launch in a large pack, or from EOS start when many files are open
 * by then. When EOS starts, the EOS library's own
 * imports of socket, pipe, accept and close are pointed at the wrappers below and the held numbers become the reserve
 * here without being closed, so no other thread can take them. Java keeps the adopted streams referenced for good, as
 * collecting one would close a number EOS uses. Nothing else in the process is affected, and only descriptors from the
 * reserve are replaced. With the reserve empty a call fails with EMFILE, which costs one connection instead of the
 * network thread.
 *
 * This is C rather than a JVM callback because EOS closes descriptors on threads that are exiting.
 *
 * Build: clang -dynamiclib -O2 -Wall -Wextra -arch arm64 -arch x86_64 -mmacosx-version-min=11.0 \
 *          -o src/main/resources/natives/libpolyplus-eos-fds.dylib src/main/native/eos_low_fds.c
 */
#include <dlfcn.h>
#include <errno.h>
#include <mach-o/dyld.h>
#include <mach-o/loader.h>
#include <mach-o/nlist.h>
#include <pthread.h>
#include <string.h>
#include <sys/select.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <unistd.h>

#define EXPORT __attribute__((visibility("default")))

enum { NOT_OURS, HELD, LENT };

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static unsigned char state[FD_SETSIZE];
static int held;
static int placeholder = -1;
static int installed;

static int lower(int fd) {
    if (fd < FD_SETSIZE) return fd;
    int saved = errno;
    int result = -1;
    pthread_mutex_lock(&lock);
    for (int low = 0; held > 0 && low < FD_SETSIZE; low++) {
        if (state[low] != HELD) continue;
        if (dup2(fd, low) == low) {
            state[low] = LENT;
            held--;
            result = low;
        }
        break;
    }
    pthread_mutex_unlock(&lock);
    close(fd);
    errno = result < 0 ? EMFILE : saved;
    return result;
}

static int eos_close(int fd);

static int eos_socket(int domain, int type, int protocol) {
    return lower(socket(domain, type, protocol));
}

static int eos_accept(int fd, struct sockaddr *address, socklen_t *length) {
    return lower(accept(fd, address, length));
}

static int eos_pipe(int ends[2]) {
    int raw[2];
    if (pipe(raw) != 0) return -1;
    int read_end = lower(raw[0]);
    int write_end = lower(raw[1]);
    if (read_end < 0 || write_end < 0) {
        if (read_end >= 0) eos_close(read_end);
        if (write_end >= 0) eos_close(write_end);
        errno = EMFILE;
        return -1;
    }
    ends[0] = read_end;
    ends[1] = write_end;
    return 0;
}

static int eos_close(int fd) {
    if (fd >= 0 && fd < FD_SETSIZE) {
        int saved = errno;
        int reclaimed = 0;
        pthread_mutex_lock(&lock);
        if (state[fd] == HELD) {
            pthread_mutex_unlock(&lock);
            errno = EBADF;
            return -1;
        }
        if (state[fd] == LENT) {
            if (dup2(placeholder, fd) == fd) {
                state[fd] = HELD;
                held++;
                reclaimed = 1;
            } else {
                state[fd] = NOT_OURS;
            }
        }
        pthread_mutex_unlock(&lock);
        errno = saved;
        if (reclaimed) return 0;
    }
    return close(fd);
}

EXPORT int polyplus_eos_fds_adopt(long long device, long long inode) {
    pthread_mutex_lock(&lock);
    if (placeholder < 0) placeholder = socket(AF_UNIX, SOCK_DGRAM, 0);
    for (int fd = 0; placeholder >= 0 && fd < FD_SETSIZE; fd++) {
        struct stat file;
        if (state[fd] != NOT_OURS || fstat(fd, &file) != 0) continue;
        if (file.st_dev != (dev_t) device || file.st_ino != (ino_t) inode) continue;
        state[fd] = HELD;
        held++;
    }
    int result = held;
    pthread_mutex_unlock(&lock);
    return result;
}

EXPORT int polyplus_eos_fds_release(void) {
    pthread_mutex_lock(&lock);
    for (int fd = 0; fd < FD_SETSIZE; fd++) {
        if (state[fd] != HELD) continue;
        close(fd);
        state[fd] = NOT_OURS;
    }
    held = 0;
    if (placeholder >= 0) close(placeholder);
    placeholder = -1;
    pthread_mutex_unlock(&lock);
    return 0;
}

EXPORT int polyplus_eos_fds_held(void) {
    pthread_mutex_lock(&lock);
    int result = held;
    pthread_mutex_unlock(&lock);
    return result;
}

static const struct {
    const char *name;
    void *wrapper;
} IMPORTS[] = {
    {"_close", (void *) eos_close},
    {"_socket", (void *) eos_socket},
    {"_accept", (void *) eos_accept},
    {"_pipe", (void *) eos_pipe},
};

#define IMPORT_COUNT ((int) (sizeof(IMPORTS) / sizeof(IMPORTS[0])))
#define MAX_SECTIONS 16

static int find_slots(const struct mach_header_64 *header, void **slots[IMPORT_COUNT]) {
    const struct section_64 *sections[MAX_SECTIONS];
    int section_count = 0;
    intptr_t slide = 0;
    const struct segment_command_64 *linkedit = NULL;
    const struct symtab_command *symtab = NULL;
    const struct dysymtab_command *dysymtab = NULL;

    const struct load_command *command = (const struct load_command *) (header + 1);
    for (uint32_t i = 0; i < header->ncmds; i++) {
        if (command->cmd == LC_SYMTAB) symtab = (const void *) command;
        if (command->cmd == LC_DYSYMTAB) dysymtab = (const void *) command;
        if (command->cmd == LC_SEGMENT_64) {
            const struct segment_command_64 *segment = (const void *) command;
            if (strcmp(segment->segname, SEG_TEXT) == 0) slide = (intptr_t) header - (intptr_t) segment->vmaddr;
            if (strcmp(segment->segname, SEG_LINKEDIT) == 0) linkedit = segment;
            int writable = (segment->initprot & VM_PROT_WRITE) && !(segment->flags & SG_READ_ONLY);
            const struct section_64 *section = (const void *) (segment + 1);
            for (uint32_t s = 0; writable && s < segment->nsects; s++) {
                uint32_t type = section[s].flags & SECTION_TYPE;
                if (type != S_LAZY_SYMBOL_POINTERS && type != S_NON_LAZY_SYMBOL_POINTERS) continue;
                if (section_count < MAX_SECTIONS) sections[section_count++] = &section[s];
            }
        }
        command = (const void *) ((const char *) command + command->cmdsize);
    }
    if (!linkedit || !symtab || !dysymtab) return 0;

    const char *base = (const char *) (slide + linkedit->vmaddr - linkedit->fileoff);
    const struct nlist_64 *symbols = (const void *) (base + symtab->symoff);
    const char *strings = base + symtab->stroff;
    const uint32_t *indirect = (const void *) (base + dysymtab->indirectsymoff);

    int found = 0;
    for (int s = 0; s < section_count; s++) {
        void **pointers = (void **) (slide + sections[s]->addr);
        for (uint64_t i = 0; i < sections[s]->size / sizeof(void *); i++) {
            uint32_t symbol = indirect[sections[s]->reserved1 + i];
            if (symbol & (INDIRECT_SYMBOL_LOCAL | INDIRECT_SYMBOL_ABS)) continue;
            const char *name = strings + symbols[symbol].n_un.n_strx;
            for (int n = 0; n < IMPORT_COUNT; n++) {
                if (slots[n] || strcmp(name, IMPORTS[n].name) != 0) continue;
                slots[n] = &pointers[i];
                found++;
            }
        }
    }
    return found;
}

EXPORT int polyplus_eos_fds_install(void) {
    if (installed) return 0;
    for (uint32_t i = _dyld_image_count(); i-- > 0;) {
        const struct mach_header_64 *header = (const void *) _dyld_get_image_header(i);
        Dl_info image;
        if (!header || !dladdr(header, &image) || image.dli_fbase != (const void *) header) continue;
        if (!image.dli_fname || !strstr(image.dli_fname, "libEOSSDK-Mac-Shipping")) continue;
        if (header->magic != MH_MAGIC_64) return -1;

        void **slots[IMPORT_COUNT] = {0};
        if (find_slots(header, slots) != IMPORT_COUNT) return -1;
        for (int n = 0; n < IMPORT_COUNT; n++) __atomic_store_n(slots[n], IMPORTS[n].wrapper, __ATOMIC_RELEASE);
        installed = 1;
        return 0;
    }
    return -1;
}

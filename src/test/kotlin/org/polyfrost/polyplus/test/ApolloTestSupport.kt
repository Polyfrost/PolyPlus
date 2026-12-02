package org.polyfrost.polyplus.test

import com.google.protobuf.Any
import com.google.protobuf.Message
import com.google.protobuf.util.JsonFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.polyfrost.polyplus.server.ServerCommand
import org.polyfrost.polyplus.server.apollo.ApolloProtocol

/** Runs one Apollo message through the protobuf decoder and both proto-JSON spellings. */
internal class ApolloTestSupport(private val knownKeys: Collection<String>, vararg messages: Message) {
    private val typeRegistry = JsonFormat.TypeRegistry.newBuilder().apply { messages.forEach { add(it.descriptorForType) } }.build()

    fun decodeAll(message: Message): List<ApolloProtocol.Decoded> {
        val any = Any.pack(message)
        val printer = JsonFormat.printer().usingTypeRegistry(typeRegistry)
        return listOf(
            ApolloProtocol.decode(any.toByteArray(), knownKeys),
            ApolloProtocol.decodeJson(printer.print(any).toByteArray(), knownKeys),
            ApolloProtocol.decodeJson(printer.preservingProtoFieldNames().print(any).toByteArray(), knownKeys),
        )
    }

    fun assertCommands(expected: List<ServerCommand>?, message: Message) {
        for (decoded in decodeAll(message)) {
            assertEquals(message.descriptorForType.fullName, decoded.type)
            assertEquals(expected, decoded.commands)
        }
    }
}

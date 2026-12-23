#version 330
//? if < 1.21.4 {
/*#define ModelOffset ChunkOffset
*///?}
//? if >= 26.4 {
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <minecraft:terrainglobals.glsl>
#ifndef MULTIDRAW_TERRAIN
    #include <minecraft:chunksection.glsl>
#endif

#ifdef MULTIDRAW_TERRAIN
layout(location = 0) in ivec3 ChunkPosition;
layout(location = 1) in float ChunkVisibility;
layout(location = 2) in ivec2 BufferStartOffsets;
#endif

uniform sampler2D Sampler2;
uniform usamplerBuffer TerrainVertexBuffer;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out float chunkVisibility;
layout(location = 5) out float waveFront;

vec3 unpackPosition(int packed) {
    return vec3((packed & 0xFF) - 7, ((packed >> 8) & 0xFF) - 7, ((packed >> 16) & 0xFF) - 7) / 15.0f;
}

vec4 unpackUnorm(uint packed) {
    return vec4((packed & 0xFFu), ((packed >> 8u) & 0xFFu), ((packed >> 16u) & 0xFFu), ((packed >> 24u) & 0xFFu)) / 255.0f;
}

struct VertexData {
    vec3 position;
    vec4 color;
    vec2 UV0;
    vec2 UV2;
};

VertexData decodeVertex(usamplerBuffer vertexBuffer, ivec2 vertexBufferOffsets, int vertexID) {
    int faceID = vertexID >> 2;
    int cornerID = vertexID & 3;

    int startOffset = vertexBufferOffsets.x + faceID * PER_FACE_INCREMENT;

    uvec4 packedData1 = texelFetch(vertexBuffer, startOffset);
    uvec4 packedData2 = texelFetch(vertexBuffer, startOffset + 1);

    int posPacked = int(packedData1.x);
    uint colorPacked = packedData1.y;
    int bakedQuadIndex = int(packedData2.y);

    uint brightnessPacked = packedData1.z;
    uint brightnessShiftVal = 8u * uint(cornerID);
    uint brightnessUint = (brightnessPacked >> brightnessShiftVal) & 0xFFu;
    float brightness = brightnessUint / 255.0;

    uint lightCoord01 = packedData1.w;
    uint lightCoord23 = packedData2.r;
    uint lightCoordUint = ((cornerID >> 1) == 1) ? lightCoord23 : lightCoord01;

    uint shiftVal = 16u * (uint(cornerID) & 1u);
    lightCoordUint = (lightCoordUint >> shiftVal) & 0xFFFFu;
    vec2 UV2 = unpackUnorm(lightCoordUint).xy;

    int bakedQuadBufferIndex = vertexBufferOffsets.y + (bakedQuadIndex * PER_BAKED_FACE_INCREMENT) + cornerID * PER_BAKED_FACE_VERTEX_INCREMENT;
    vec4 bakedPackedData1 = uintBitsToFloat(texelFetch(vertexBuffer, bakedQuadBufferIndex));
    float uv0V = uintBitsToFloat(texelFetch(vertexBuffer, bakedQuadBufferIndex + 1).r);

    vec3 position = unpackPosition(posPacked) + vec3(bakedPackedData1.x, bakedPackedData1.y, bakedPackedData1.z);
    vec4 color = vec4(unpackUnorm(colorPacked).yzw * brightness, 1.0f);
    vec2 UV0 = vec2(bakedPackedData1.w, uv0V);

    return VertexData(position, color, UV0, UV2);
}
//?} elif >= 26.3 {
//#extension GL_ARB_separate_shader_objects : require
//
//#include <minecraft:fog.glsl>
//#include <minecraft:globals.glsl>
//#include <minecraft:projection.glsl>
//#include <minecraft:sample_lightmap.glsl>
//#include <minecraft:terrainglobals.glsl>
//#ifndef MULTIDRAW_TERRAIN
//    #include <minecraft:chunksection.glsl>
//#endif
//
//layout(location = 0) in vec3 Position;
//layout(location = 1) in vec4 Color;
//layout(location = 2) in vec2 UV0;
//layout(location = 3) in ivec2 UV2;
//#ifdef MULTIDRAW_TERRAIN
//layout(location = 4) in ivec3 ChunkPosition;
//layout(location = 5) in float ChunkVisibility;
//#endif
//
//uniform sampler2D Sampler2;
//
//layout(location = 0) out float sphericalVertexDistance;
//layout(location = 1) out float cylindricalVertexDistance;
//layout(location = 2) out vec4 vertexColor;
//layout(location = 3) out vec2 texCoord0;
//layout(location = 4) out float chunkVisibility;
//layout(location = 5) out float waveFront;
//?} elif >= 1.21.8 {
/*#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:projection.glsl>
*///?} else {
/*#moj_import <fog.glsl>
*///?}
//? if < 1.21.8 {
/*
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ModelOffset;
uniform float GameTime;
uniform float LobbyAim;
*///?}
//? if >= 1.21.11 && < 26.3 {
/*#moj_import <minecraft:chunksection.glsl>
*///?}
//? if >= 26.1 && < 26.3 {
/*#moj_import <minecraft:sample_lightmap.glsl>
*///?}
//? if < 26.3 {
/*
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

uniform sampler2D Sampler2;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out float chunkVisibility;
out float waveFront;
*///?}
//? if >= 1.21.8 {
#define AIM_DISTANCE FogEnvironmentalEnd
//?} else {
/*#define AIM_DISTANCE LobbyAim
*///?}
//? if < 26.1 {
/*
vec4 sample_lightmap(sampler2D lightMap, ivec2 uv) {
    return texture(lightMap, clamp((uv / 256.0) + 0.5 / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
}
*///?}

const float SECONDS_PER_DAY = 1200.0;
const float WAVE_SPEED = 28.0;
const float WAVE_WIDTH = 10.0;
const float WAVE_DEPTH = 4.0;
const float WAVE_CREST = 0.5;

void main() {
    //? if >= 26.4 {
    VertexData vertexData = decodeVertex(TerrainVertexBuffer, BufferStartOffsets, gl_VertexIndex);
    vec3 pos = vertexData.position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    //?} elif >= 1.21.11 {
    //vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    //?} else {
    /*vec3 pos = Position + ModelOffset;
    *///?}

    float seconds = GameTime * SECONDS_PER_DAY;
    float distanceToAim = AIM_DISTANCE;
    vec3 forward = -vec3(ModelViewMat[0][2], ModelViewMat[1][2], ModelViewMat[2][2]);
    vec3 aim = forward * distanceToAim;
    float level = length(forward.xz) + 1e-4;
    vec2 across = forward.xz / level;
    float aimAlong = level * distanceToAim;
    float dip = atan(-forward.y, level) + atan(1.0 / ProjMat[1][1]);
    float start = dip <= 0.0 ? aimAlong : (dip >= 1.5707 ? 0.0 : clamp(-aim.y / tan(dip), 0.0, aimAlong));
    float fromAim = max(dot(pos.xz, across) - start, 0.0);
    float behindFront = seconds * WAVE_SPEED - fromAim;
    float risen = clamp(behindFront / WAVE_WIDTH, 0.0, 1.0);
    float eased = risen * risen * (3.0 - 2.0 * risen);
    float crest = sin(risen * 3.14159) * WAVE_CREST;
    pos.y += (eased - 1.0) * WAVE_DEPTH + crest;
    waveFront = behindFront;

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    //? if >= 1.21.8 {
    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    //?} else {
    /*sphericalVertexDistance = fog_distance(pos, 0);
    cylindricalVertexDistance = fog_distance(pos, 1);
    *///?}
    //? if >= 26.4 {
    vertexColor = vertexData.color * sample_lightmap(Sampler2, vertexData.UV2);
    texCoord0 = vertexData.UV0;
    //?} else {
    //vertexColor = Color * sample_lightmap(Sampler2, UV2);
    //texCoord0 = UV0;
    //?}

    //? if >= 1.21.11 {
    const float chunkFullyVisibleRange = 16.0;
    float dist = length(pos);
    chunkVisibility = mix(1.0, ChunkVisibility, clamp((dist - chunkFullyVisibleRange) / chunkFullyVisibleRange, 0.0, 1.0));
    //?} else {
    /*chunkVisibility = 1.0;
    *///?}
}

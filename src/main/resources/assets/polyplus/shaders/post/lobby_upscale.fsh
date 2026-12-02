//? if = 1.8.9 {
/*#version 120
#define texture texture2D
#define fragColor gl_FragColor
*///?} else {
#version 330
//?}
//? if >= 26.3
#extension GL_ARB_separate_shader_objects : require
//? if < 1.21.4 {
/*#define InSampler DiffuseSampler
*///?}

uniform sampler2D InSampler;
uniform sampler2D SkySampler;

//? if = 1.8.9 {
/*uniform vec2 InSize;
*///?}

//? if >= 26.3 {
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
//?} elif > 1.8.9 {
/*in vec2 texCoord;
out vec4 fragColor;
*///?} else {
/*varying vec2 texCoord;
*///?}

const float DETAIL_FLOOR = 0.03;
const float DETAIL_LIMIT = 3.0;

vec2 lowSize() {
    //? if = 1.8.9 {
    /*return max(InSize, vec2(1.0));
    *///?} else {
    return vec2(textureSize(InSampler, 0));
    //?}
}

void main() {
    vec4 low = texture(InSampler, texCoord);
    vec3 color = low.rgb;
    if (low.a > 0.004) {
        vec2 spread = 0.25 / lowSize();
        vec3 sharp = texture(SkySampler, texCoord).rgb;
        vec3 soft = texture(SkySampler, texCoord - spread).rgb;
        soft += texture(SkySampler, texCoord + vec2(spread.x, -spread.y)).rgb;
        soft += texture(SkySampler, texCoord + vec2(-spread.x, spread.y)).rgb;
        soft += texture(SkySampler, texCoord + spread).rgb;
        soft *= 0.25;
        vec3 detail = clamp((sharp + DETAIL_FLOOR) / (soft + DETAIL_FLOOR), 0.0, DETAIL_LIMIT);
        color = clamp(color * mix(vec3(1.0), detail, low.a), 0.0, 1.0);
    }
    fragColor = vec4(color, 1.0);
}

#version 150

// Mine-imator style depth-of-field composite. Blends a sharp scene copy with
// the Dual Kawase blurred copy based on linearized view-space depth distance
// from FocusDepth outside the sharp Range band, fading smoothly over FadeSize.

uniform sampler2D DiffuseSampler;
uniform sampler2D BlurSampler;
uniform sampler2D DepthSampler;

uniform float FocusDepth;
uniform float Range;
uniform float FadeSize;
uniform float BlurForeground;
uniform float Near;
uniform float Far;

in vec2 texCoord;

out vec4 fragColor;

float linearizeDepth(float depthSample) {
    float zNdc = depthSample * 2.0 - 1.0;
    float denominator = max(Far + Near - zNdc * (Far - Near), 0.0001);

    return (2.0 * Near * Far) / denominator;
}

float computeCoc(float linearDepth) {
    float delta = linearDepth - FocusDepth;

    if (BlurForeground < 0.5 && delta < 0.0) {
        return 0.0;
    }

    float distanceFromFocus = abs(delta);
    float halfRange = max(Range * 0.5, 0.0);
    float fade = max(FadeSize, 0.001);
    float rawCoc = clamp((distanceFromFocus - halfRange) / fade, 0.0, 1.0);

    return smoothstep(0.0, 1.0, rawCoc);
}

void main() {
    vec4 sharp = texture(DiffuseSampler, texCoord);
    vec3 blurred = texture(BlurSampler, texCoord).rgb;
    float rawDepth = texture(DepthSampler, texCoord).r;
    float linearDepth = linearizeDepth(rawDepth);
    float coc = computeCoc(linearDepth);

    vec3 mixed = mix(sharp.rgb, blurred, coc);

    fragColor = vec4(mixed, sharp.a);
}

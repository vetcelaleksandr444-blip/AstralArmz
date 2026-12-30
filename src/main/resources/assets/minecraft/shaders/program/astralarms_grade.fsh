#version 150

uniform sampler2D DiffuseSampler;
in vec2 texCoord;
out vec4 fragColor;

// Cinematic "stopped time" look: indigo shadows, warm gold highlights, soft vignette.
void main() {
    vec3 c = texture(DiffuseSampler, texCoord).rgb;
    float l = dot(c, vec3(0.299, 0.587, 0.114));
    vec3 muted = mix(vec3(l), c, 0.45);
    vec3 shadows = vec3(0.72, 0.82, 1.22);
    vec3 lights = vec3(1.18, 1.04, 0.82);
    vec3 graded = muted * mix(shadows, lights, smoothstep(0.15, 0.75, l));
    graded = mix(graded, graded * graded * (3.0 - 2.0 * graded), 0.35);
    graded += vec3(0.02, 0.01, 0.06) * (1.0 - l);
    float d = distance(texCoord, vec2(0.5));
    graded *= 1.0 - smoothstep(0.35, 0.85, d) * 0.55;
    fragColor = vec4(clamp(graded, 0.0, 1.0), 1.0);
}

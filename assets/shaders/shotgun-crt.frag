#ifdef GL_ES
precision mediump float;
#endif
varying vec4 v_color;
varying vec2 v_texCoords;
uniform sampler2D u_texture;
uniform vec2 u_resolution;
uniform float u_strength;

vec3 source(vec2 uv) {
    return texture2D(u_texture, clamp(uv, vec2(0.0), vec2(1.0))).rgb;
}
vec3 fringe(vec2 uv, float dx) {
    vec3 c = source(uv);
    c.r = 0.6 * c.r + 0.4 * source(uv + vec2(dx, 0.0)).r;
    c.b = 0.6 * c.b + 0.4 * source(uv - vec2(dx, 0.0)).b;
    return c;
}
float rowNoise(float row) {
    // Fixed noise: no flashing, no dependency on the gameplay clock.
    return fract(sin(row * 12.9898 + 7.0) * 43758.5453);
}
void main() {
    vec2 uv = v_texCoords;
    vec3 original = source(uv);
    float dx = 1.0 / u_resolution.x;
    vec3 color = 0.12 * fringe(uv - vec2(dx, 0.0), dx)
               + 0.76 * fringe(uv, dx)
               + 0.12 * fringe(uv + vec2(dx, 0.0), dx);
    float row = floor(uv.y * u_resolution.y);
    float band = mod(row, 4.0);
    vec3 tint;
    if (band < 1.0) tint = vec3(1.20, 0.96, 1.20);
    else if (band < 2.0) tint = vec3(0.98, 0.90, 0.97);
    else if (band < 3.0) tint = vec3(0.87, 1.04, 0.88);
    else tint = vec3(0.95, 1.25, 0.97);
    color *= tint;
    color *= 1.0 + (rowNoise(row) - 0.5) * 0.024;
    vec2 centered = uv - 0.5;
    color *= 1.0 - 0.20 * dot(centered, centered);
    gl_FragColor = vec4(mix(original, clamp(color, 0.0, 1.0), u_strength), 1.0) * v_color;
}

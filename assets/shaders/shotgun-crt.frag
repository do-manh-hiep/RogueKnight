#ifdef GL_ES
precision mediump float;
#endif

varying vec4 v_color;
varying vec2 v_texCoords;

uniform sampler2D u_texture;
uniform vec2 u_resolution;
uniform float u_strength;

// Có thể chỉnh các giá trị này sau khi xem trong game.
const float GRAIN_AMOUNT = 0.14;
const float ROW_NOISE_AMOUNT = 0.055;
const float RGB_OFFSET = 1.15;
const float GLOW_AMOUNT = 0.12;
const float VIGNETTE_AMOUNT = 0.28;

vec3 source(vec2 uv) {
    return texture2D(
        u_texture,
        clamp(uv, vec2(0.0), vec2(1.0))
    ).rgb;
}

// Hash không dùng sin để tránh phép nhân số lớn trên mediump.
float noise(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

vec3 fringe(vec2 uv, vec2 pixel) {
    vec2 offset = vec2(pixel.x * RGB_OFFSET, 0.0);

    vec3 center = source(uv);

    return vec3(
        mix(center.r, source(uv + offset).r, 0.75),
        center.g,
        mix(center.b, source(uv - offset).b, 0.75)
    );
}

vec3 brightPart(vec3 color) {
    return max(color - vec3(0.55), vec3(0.0));
}

void main() {
    vec2 uv = v_texCoords;
    vec2 resolution = max(u_resolution, vec2(1.0));
    vec2 pixel = 1.0 / resolution;

    vec3 original = source(uv);

    vec2 position = floor(uv * resolution);
    float row = position.y;

    // Lệch ngang rất nhẹ theo từng hàng.
    float rowOffset =
        (noise(vec2(row, 19.0)) - 0.5) * 0.65;

    vec2 signalUv = uv + vec2(rowOffset * pixel.x, 0.0);

    // Giữ hình rõ nhưng làm mềm nhẹ theo chiều ngang.
    vec3 color =
          fringe(signalUv - vec2(pixel.x, 0.0), pixel) * 0.10
        + fringe(signalUv, pixel) * 0.80
        + fringe(signalUv + vec2(pixel.x, 0.0), pixel) * 0.10;

    // Ánh sáng từ vùng sáng lan nhẹ sang các pixel cạnh bên.
    vec3 glow =
          brightPart(source(signalUv + vec2(pixel.x * 2.0, 0.0)))
        + brightPart(source(signalUv - vec2(pixel.x * 2.0, 0.0)))
        + brightPart(source(signalUv + vec2(0.0, pixel.y)))
        + brightPart(source(signalUv - vec2(0.0, pixel.y)));

    color += glow * (GLOW_AMOUNT * 0.25);

    // Sọc quét: một hàng tối trong mỗi nhóm bốn hàng.
    float band = mod(row, 4.0);
    float scanline = band < 1.0 ? 0.77 : 1.035;
    color *= scanline;

    // Màu phosphor nhẹ, tránh các dải xanh/tím quá gắt.
    vec3 tint;

    if (band < 1.0) {
        tint = vec3(1.04, 0.96, 1.04);
    } else if (band < 2.0) {
        tint = vec3(1.02, 0.98, 1.01);
    } else if (band < 3.0) {
        tint = vec3(0.97, 1.03, 0.98);
    } else {
        tint = vec3(0.98, 1.04, 1.00);
    }

    color *= tint;

    // Nhiễu theo hàng: thay đổi độ sáng giữa các hàng.
    float rowNoise = noise(vec2(row, 47.0)) - 0.5;
    color *= 1.0 + rowNoise * ROW_NOISE_AMOUNT;

    // Nhiễu hạt trên toàn màn hình.
    float grain = noise(position) - 0.5;

    float luminance = dot(
        color,
        vec3(0.299, 0.587, 0.114)
    );

    // Vùng tối nhận ít nhiễu hơn để nền không bị trắng xám.
    float grainMask = mix(
        0.30,
        1.0,
        smoothstep(0.0, 0.65, luminance)
    );

    color += vec3(grain * GRAIN_AMOUNT * grainMask);

    // Tăng tương phản nhẹ.
    color = (color - 0.5) * 1.055 + 0.5;

    // Tối nhẹ ở các góc.
    vec2 centered = uv - 0.5;
    color *= 1.0 - VIGNETTE_AMOUNT * dot(centered, centered);

    color = clamp(color, 0.0, 1.0);

    gl_FragColor = vec4(
        mix(original, color, clamp(u_strength, 0.0, 1.0)),
        1.0
    ) * v_color;
}
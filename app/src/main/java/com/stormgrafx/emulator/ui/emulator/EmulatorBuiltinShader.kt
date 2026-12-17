package com.stormgrafx.emulator.ui.emulator

internal val BUILTIN_GLES3_DISPLAY_SHADER = """
#ifdef STORM_VERTEX_SHADER
precision highp float;
layout(location = 0) in vec2 a_pos;
layout(location = 1) in vec2 a_uv;
out vec2 v_uv;
void main() {
    v_uv = a_uv;
    gl_Position = vec4(a_pos, 0.0, 1.0);
}
#endif

#ifdef STORM_FRAGMENT_SHADER
precision highp float;
precision highp int;

uniform sampler2D u_tex;
uniform sampler2D u_prev_tex;
uniform vec2 u_emu_lcd_size;
uniform vec2 u_render_size;
uniform int u_display_mode;
uniform float u_lcd_is_grayscale;
uniform float u_integer_scaling;
uniform float u_color_correction_strength;
uniform vec3 u_red_color;
uniform vec3 u_green_color;
uniform vec3 u_blue_color;
uniform float u_input_gamma;
uniform float u_ghosting;

in vec2 v_uv;
out vec4 frag_color;

vec4 sample_color_correct(vec2 uv) {
    vec2 cuv = clamp(uv, vec2(0.0), vec2(1.0));
    vec4 curr = texture(u_tex, cuv);
    if (u_ghosting > 0.001) {
        vec4 prev = texture(u_prev_tex, cuv);
        curr = mix(curr, prev, clamp(u_ghosting * 0.55, 0.0, 0.65));
    }
    if (u_color_correction_strength > 0.001) {
        vec3 lin = pow(max(curr.rgb, vec3(0.0)), vec3(max(u_input_gamma, 1.0)));
        vec3 corrected = lin.r * u_red_color + lin.g * u_green_color + lin.b * u_blue_color;
        corrected = pow(clamp(corrected, 0.0, 1.0), vec3(1.0 / 2.2));
        curr.rgb = mix(curr.rgb, corrected, clamp(u_color_correction_strength, 0.0, 1.0));
    }
    return curr;
}

float dist_ycbcr(vec3 a, vec3 b) {
    const vec3 w = vec3(0.2627, 0.6780, 0.0593);
    vec3 d = a - b;
    float y = dot(d, w);
    float cb = (0.5 / (1.0 - w.b)) * (d.b - y);
    float cr = (0.5 / (1.0 - w.r)) * (d.r - y);
    return sqrt(y * y + cb * cb + cr * cr);
}

bool pix_eq(vec3 a, vec3 b) {
    return dist_ycbcr(a, b) < (30.0 / 255.0);
}

vec4 xbrz_lite_pass(vec2 invSize, vec2 texSize) {
    vec2 pos = fract(v_uv * texSize) - vec2(0.5);
    vec2 coord = v_uv - pos * invSize;
    vec3 cE = sample_color_correct(coord).rgb;
    vec3 cB = sample_color_correct(coord + vec2(0.0, -invSize.y)).rgb;
    vec3 cD = sample_color_correct(coord + vec2(-invSize.x, 0.0)).rgb;
    vec3 cF = sample_color_correct(coord + vec2(invSize.x, 0.0)).rgb;
    vec3 cH = sample_color_correct(coord + vec2(0.0, invSize.y)).rgb;
    vec3 res = cE;
    if (!pix_eq(cE, cF) && !pix_eq(cE, cH) && pix_eq(cF, cH)) {
        float w = smoothstep(0.0, 0.65, pos.x + pos.y);
        res = mix(res, mix(cF, cH, 0.5), w * 0.72);
    }
    if (!pix_eq(cE, cD) && !pix_eq(cE, cH) && pix_eq(cD, cH)) {
        float w = smoothstep(0.0, 0.65, -pos.x + pos.y);
        res = mix(res, mix(cD, cH, 0.5), w * 0.72);
    }
    if (!pix_eq(cE, cF) && !pix_eq(cE, cB) && pix_eq(cF, cB)) {
        float w = smoothstep(0.0, 0.65, pos.x - pos.y);
        res = mix(res, mix(cF, cB, 0.5), w * 0.72);
    }
    if (!pix_eq(cE, cD) && !pix_eq(cE, cB) && pix_eq(cD, cB)) {
        float w = smoothstep(0.0, 0.65, -pos.x - pos.y);
        res = mix(res, mix(cD, cB, 0.5), w * 0.72);
    }
    return vec4(res, 1.0);
}

void main() {
    vec2 texSize = max(u_emu_lcd_size, vec2(1.0));
    vec2 renSize = max(u_render_size, vec2(1.0));
    vec2 invSize = 1.0 / texSize;
    float smoothW = texSize.x / renSize.x;
    float smoothH = texSize.y / renSize.y;
    vec2 pixSub = fract(v_uv * texSize);

    vec4 sharpSample = sample_color_correct((floor(v_uv * texSize) + 0.5) * invSize);
    vec4 baseVal = sharpSample;
    if (u_integer_scaling <= 0.5 && u_display_mode != 0) {
        vec2 ip = (floor(v_uv * texSize - 0.5) + 0.5) * invSize;
        vec2 residual = fract(v_uv * texSize + 0.5);
        vec4 v0 = sample_color_correct(ip);
        vec4 v1 = sample_color_correct(ip + vec2(invSize.x, 0.0));
        vec4 v2 = sample_color_correct(ip + vec2(0.0, invSize.y));
        vec4 v3 = sample_color_correct(ip + invSize);
        vec2 sDim = vec2(smoothW, smoothH);
        vec2 alpha = vec2(
            smoothstep(0.5 - sDim.x * 0.5, 0.5 + sDim.x * 0.5, residual.x),
            smoothstep(0.5 - sDim.y * 0.5, 0.5 + sDim.y * 0.5, residual.y)
        );
        baseVal = mix(mix(v0, v1, alpha.x), mix(v2, v3, alpha.x), alpha.y);
    }

    vec4 outCol = baseVal;
    int mode = u_display_mode;

    if (mode == 0) {
        outCol = sharpSample;
    } else if (mode == 1) {
        vec2 sub = fract(v_uv * texSize - 0.5);
        vec2 ip = (floor(v_uv * texSize - 0.5) + 0.5) * invSize;
        vec4 v0 = sample_color_correct(ip);
        vec4 v1 = sample_color_correct(ip + vec2(invSize.x, 0.0));
        vec4 v2 = sample_color_correct(ip + vec2(0.0, invSize.y));
        vec4 v3 = sample_color_correct(ip + invSize);
        outCol = mix(mix(v0, v1, sub.x), mix(v2, v3, sub.x), sub.y);
    } else if (mode == 2) {
        // CRT Scanlines
        float scan = 0.78 + 0.22 * sin(pixSub.y * 6.2831853);
        float blend = mix(scan, 1.0, clamp(smoothH * 0.85, 0.0, 1.0));
        outCol.rgb *= blend;
    } else if (mode == 3) {
        // Sharp LCD Grid
        float gx = smoothstep(0.0, smoothW, pixSub.x) - smoothstep(1.0 - smoothW, 1.0, pixSub.x);
        float gy = smoothstep(0.0, smoothH, pixSub.y) - smoothstep(1.0 - smoothH, 1.0, pixSub.y);
        float grid = mix(0.68, 1.0, gx * gy);
        outCol = mix(vec4(baseVal.rgb * grid, 1.0), baseVal, clamp(smoothW, 0.0, 1.0));
    } else if (mode == 4) {
        // RGB Subpixel / CRT Shadow Mask
        float expn = 0.14;
        float swSub = smoothW * 1.45;
        float rf = smoothstep(0.0, swSub, pixSub.x) - smoothstep(0.33 - swSub, 0.33 + expn, pixSub.x);
        float gf = smoothstep(0.33 - expn * 0.5, 0.33 + swSub, pixSub.x) - smoothstep(0.66 - swSub, 0.66 + expn * 0.5, pixSub.x);
        float bf = smoothstep(0.66 - expn, 0.66 + swSub, pixSub.x) - smoothstep(1.0 - swSub, 1.0, pixSub.x);
        float scanY = (smoothstep(0.0, smoothH, pixSub.y) - smoothstep(1.0 - smoothH, 1.0, pixSub.y)) * 0.24 + 0.76;
        vec3 subCol = baseVal.rgb;
        subCol.r *= clamp(mix(0.62, 1.0, rf) * 1.28, 0.0, 1.0);
        subCol.g *= clamp(mix(0.62, 1.0, gf) * 1.28, 0.0, 1.0);
        subCol.b *= clamp(mix(0.62, 1.0, bf) * 1.28, 0.0, 1.0);
        subCol *= scanY;
        outCol = vec4(mix(subCol, baseVal.rgb, clamp(smoothW * 2.5, 0.0, 1.0)), 1.0);
    } else if (mode == 5) {
        // xBRZ-Lite
        outCol = xbrz_lite_pass(invSize, texSize);
    } else if (mode == 6) {
        // Sharp Bilinear (Quilez)
        vec2 scale = max(floor(renSize / texSize), vec2(1.0));
        vec2 region = 0.5 - (0.5 / scale);
        vec2 texel = v_uv * texSize;
        vec2 dist = fract(texel) - 0.5;
        vec2 modTexel = floor(texel) + (dist - clamp(dist, -region, region)) * scale + 0.5;
        outCol = sample_color_correct(modTexel * invSize);
    } else if (mode == 9) {
        // Dot Matrix LCD
        float d = length(pixSub - vec2(0.5));
        float dotMask = mix(1.0, 0.70, smoothstep(0.32, 0.54, d));
        outCol.rgb = mix(sharpSample.rgb * dotMask, sharpSample.rgb, clamp(smoothW, 0.0, 1.0));
    }

    if (u_lcd_is_grayscale > 0.5) {
        float luma = dot(outCol.rgb, vec3(0.299, 0.587, 0.114));
        outCol.rgb = vec3(luma);
    }
    frag_color = vec4(clamp(outCol.rgb, 0.0, 1.0), 1.0);
}
#endif
""".trimIndent()

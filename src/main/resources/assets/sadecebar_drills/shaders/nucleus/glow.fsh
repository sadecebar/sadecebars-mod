#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
in vec3 world;
in vec2 uv;
in vec4 tone;
in vec3 normal;
flat in vec4 mat; // kind, strength / 16, spare
out vec4 frag;
// everything that only adds light
void main() {
    int kind = int(mat.x * 255.0 + 0.5);
    float power = mat.y * 16.0, a = tone.a;
    vec3 c = tone.rgb * tone.rgb;
    if (kind == 0) { // square spark with a small halo
        vec2 q = abs(uv);
        float core = step(max(q.x, q.y), 0.42), halo = exp(-dot(uv, uv) * 3.5) * 0.22;
        a *= core + halo * (1.0 - core);
    } else if (kind == 1) { // soft ball of light
        float r = dot(uv, uv);
        a *= max(exp(-r * 4.0) - 0.018, 0.0);
    } else if (kind == 2) { // beam: uv.x across -1..1, uv.y along in blocks
        float x = abs(uv.x), flow = noise3(vec3(floor(uv.x * 5.0), floor(uv.y * 6.0 - Cam.w * 38.0), mat.z * 255.0));
        float core = exp(-x * x * 60.0), halo = exp(-x * x * 4.0) * (0.25 + 0.75 * flow);
        c = mix(c, vec3(1.0), core * 0.38);
        a *= core * 1.1 + halo * 0.55 * (1.0 - smoothstep(0.75, 1.0, x));
    } else if (kind == 3) { // light ray in a fan: uv.x across, uv.y 0..1 from the middle outwards
        float x = abs(uv.x);
        a *= (1.0 - x) * (1.0 - x) * pow(1.0 - uv.y, 1.6) * smoothstep(0.0, 0.06, uv.y);
    } else if (kind == 4) { // rolling dust, drawn as light because it is lit from inside
        float r = length(uv), n = noise3(vec3(uv * 3.0 + mat.z * 97.0, Cam.w * 0.9)) * 0.6 + noise3(vec3(uv * 7.0 - mat.z * 31.0, Cam.w * 1.4)) * 0.4;
        a *= smoothstep(1.0, 0.2, r + (n - 0.5) * 0.9) * (0.4 + 0.9 * n);
    } else if (kind == 5) { // ghost: bright on the edges, thin scan lines
        vec3 v = normalize(Cam.xyz - world), n = normalize(normal);
        float edge = pow(1.0 - abs(dot(n, v)), 1.6), line = 0.75 + 0.25 * step(0.5, fract(world.y * 5.0 - Cam.w * 1.5));
        vec2 q = abs(uv);
        float rim = smoothstep(0.80, 0.97, max(q.x, q.y));
        a *= (0.10 + 0.55 * edge + 0.85 * rim) * line;
    } else if (kind == 6) { // ring on the floor, uv = position in ring widths
        float r = length(uv);
        a *= mat.z > 0.0 ? exp(-pow((r - 0.82) / (mat.z * 0.25), 2.0)) : exp(-pow((r - 0.82) / 0.06, 2.0)) + 0.18 * smoothstep(0.2, 0.82, r) * step(r, 0.86);
    }
    if (kind == 7) { // calm light that falls in from above: soft at the sides and at both ends, slow dust in it
        float x = abs(uv.x), y = abs(uv.y);
        a *= max(exp(-x * x * 3.2) - 0.04, 0.0) * smoothstep(1.0, 0.55, y) * (0.72 + 0.56 * noise3(vec3(world.x * 0.55 + mat.z * 40.0, world.y * 0.16 + Cam.w * 0.10, world.z * 0.55)));
    }
    if (InkMode.w > 0.5 && mat.w < 0.5) c = ink(c, keepQuick(dry(world)));
    if (Water.y > 0.5 && world.y < Water.x) c *= 0.55 * Water.w;
    frag = vec4(c * power * a, 0.0);
}

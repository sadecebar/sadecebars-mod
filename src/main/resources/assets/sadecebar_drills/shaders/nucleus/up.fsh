#version 330
uniform sampler2D In;
in vec2 uv;
out vec4 frag;
void main() { // tent, added on top of the bigger picture
    vec2 p = 1.0 / vec2(textureSize(In, 0));
    vec4 c = texture(In, uv) * 4.0;
    c += (texture(In, uv + p * vec2(1, 0)) + texture(In, uv - p * vec2(1, 0)) + texture(In, uv + p * vec2(0, 1)) + texture(In, uv - p * vec2(0, 1))) * 2.0;
    c += texture(In, uv + p) + texture(In, uv - p) + texture(In, uv + p * vec2(1, -1)) + texture(In, uv + p * vec2(-1, 1));
    frag = c / 16.0;
}

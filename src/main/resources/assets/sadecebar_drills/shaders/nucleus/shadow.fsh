#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
uniform sampler2D Sampler0;
in vec3 world;
in vec2 uv;
out vec4 frag;
void main() {
#ifndef TILES
    if (texture(Sampler0, uv).a < 0.1) discard;
#endif
    frag = vec4(length(world - Key.xyz), 0.0, 0.0, 1.0);
}

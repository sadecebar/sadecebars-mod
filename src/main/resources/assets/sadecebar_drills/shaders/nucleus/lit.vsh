#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
in vec3 Position;
in vec4 Normal;
in vec2 UV0;
in vec4 Color;
in vec4 Mat;
out vec3 world;
out vec3 normal;
out vec2 uv;
out vec4 tone;
flat out vec4 mat;
out float shade;
flat out float hero;
void main() {
    gl_Position = ViewProj * vec4(Position, 1.0);
    world = Position;
    normal = Normal.xyz;
    hero = Normal.w;
    uv = UV0;
    tone = Color;
    mat = Mat;
    shade = Mat.w;
}

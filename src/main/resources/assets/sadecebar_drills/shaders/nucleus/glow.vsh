#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
in vec3 Position;
in vec4 Normal;
in vec2 UV0;
in vec4 Color;
in vec4 Mat;
out vec3 world;
out vec2 uv;
out vec4 tone;
out vec3 normal;
flat out vec4 mat;
void main() { gl_Position = ViewProj * vec4(Position, 1.0); world = Position; uv = UV0; tone = Color; mat = Mat; normal = Normal.xyz; }

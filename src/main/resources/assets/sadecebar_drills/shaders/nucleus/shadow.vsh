#version 330
#moj_import <sadecebar_drills:nucleus_frame.glsl>
in vec3 Position;
in vec4 Normal;
in vec2 UV0;
in vec4 Color;
in vec4 Mat;
out vec3 world;
out vec2 uv;
void main() { gl_Position = LightMat * vec4(Position, 1.0); world = Position; uv = UV0; }

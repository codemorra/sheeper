#version 150

// Vanilla's position_tex, drawn over a shader pack's finished image only where the scene shows nothing but sky.

uniform sampler2D Sampler0;
uniform sampler2D SceneDepth;
uniform vec4 ColorModulator;
uniform vec2 ScreenSize;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    if (texture(SceneDepth, gl_FragCoord.xy / ScreenSize).r < 1.0) {
        discard;
    }
    vec4 color = texture(Sampler0, texCoord0) * ColorModulator;
    if (color.a == 0.0) {
        discard;
    }
    fragColor = color;
}

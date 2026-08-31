#version 120

uniform sampler2D DiffuseSampler;

varying vec2 texCoord;

uniform vec2 OutSize;

void main() {
    float cellSize = OutSize.y / 240.0;
    vec2 pixelPosition = texCoord * OutSize;
    vec2 quantisedPixel = (floor(pixelPosition / cellSize) + 0.5) * cellSize;
    vec2 quantisedUv = quantisedPixel / OutSize;

    vec4 unquantised = texture2D(DiffuseSampler, texCoord);
    vec4 quantised = texture2D(DiffuseSampler, quantisedUv);
    gl_FragColor = mix(unquantised, quantised, 0.85);
}

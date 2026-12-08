#version 150

uniform sampler2D SceneDepth;
uniform mat4 InverseViewProjection;
uniform vec3 RayOrigin;
uniform vec3 FogCylinder;
uniform vec2 FogHeights;
uniform vec4 ArenaFogTint;
uniform float FogDensity;
// 0: vertical cylinder from FogCylinder and FogHeights; 1: axis-aligned box from FogBoxMin to FogBoxMax.
uniform float FogVolumeShape;
uniform vec3 FogBoxMin;
uniform vec3 FogBoxMax;
// 0: even fog; 1: drifting wisps of uneven density.
uniform float FogSwirl;
// Seconds of animation.
uniform float FogTime;
// Camera position in world-anchored noise space.
uniform vec3 NoiseOrigin;

in vec2 texCoord;
out vec4 fragColor;

const int WISP_SAMPLES = 8;

float hash(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float noise(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x),
                   mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x),
                   mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

// Relative density of slowly rising, swaying wisps; averages about 1, so FogDensity keeps its meaning.
float wisps(vec3 p) {
    vec3 q = p * vec3(1.3, 0.8, 1.3) - vec3(0.0, FogTime * 0.45, 0.0);
    q.xz += 0.7 * vec2(sin(q.y * 0.9 + FogTime * 0.6), cos(q.y * 0.7 - FogTime * 0.5));
    float n = 0.65 * noise(q) + 0.35 * noise(q * 2.3 + vec3(FogTime * 0.25, 0.0, -FogTime * 0.2));
    return 0.2 + 1.6 * n;
}

void main() {
    float depth = texture(SceneDepth, texCoord).r;
    vec4 point = InverseViewProjection * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec3 endpoint = point.xyz / point.w;
    vec3 delta = endpoint - RayOrigin;
    float distance = length(delta);
    if (distance < 0.0001) discard;
    vec3 ray = delta / distance;
    float enter = 0.0;
    float exit = distance;

    if (FogVolumeShape > 0.5) {
        // Slab intersection; near-zero components get a tiny signed value instead of dividing by zero.
        vec3 safe = mix(vec3(0.000001), vec3(-0.000001), lessThan(ray, vec3(0.0)));
        vec3 inverse = 1.0 / mix(ray, safe, lessThan(abs(ray), vec3(0.000001)));
        vec3 near = (FogBoxMin - RayOrigin) * inverse;
        vec3 far = (FogBoxMax - RayOrigin) * inverse;
        vec3 low = min(near, far);
        vec3 high = max(near, far);
        enter = max(enter, max(max(low.x, low.y), low.z));
        exit = min(exit, min(min(high.x, high.y), high.z));
    } else {
        vec2 relative = RayOrigin.xz - FogCylinder.xy;
        // Analytic intersection avoids ray marching and confines fog to the cylinder.
        float a = dot(ray.xz, ray.xz);
        float b = dot(relative, ray.xz);
        float c = dot(relative, relative) - FogCylinder.z * FogCylinder.z;
        if (a < 0.000001) {
            if (c > 0.0) discard;
        } else {
            float discriminant = b * b - a * c;
            if (discriminant < 0.0) discard;
            float root = sqrt(discriminant);
            enter = max(enter, (-b - root) / a);
            exit = min(exit, (-b + root) / a);
        }

        if (abs(ray.y) < 0.000001) {
            if (RayOrigin.y < FogHeights.x || RayOrigin.y > FogHeights.y) discard;
        } else {
            vec2 vertical = (FogHeights - RayOrigin.y) / ray.y;
            enter = max(enter, min(vertical.x, vertical.y));
            exit = min(exit, max(vertical.x, vertical.y));
        }
    }

    float fogDistance = max(0.0, exit - enter);
    if (fogDistance <= 0.0) discard;
    float optical = fogDistance;
    if (FogSwirl > 0.0) {
        // A few samples suffice for short paths such as a thin barrier.
        float sum = 0.0;
        for (int i = 0; i < WISP_SAMPLES; i++) {
            float along = enter + (float(i) + 0.5) / float(WISP_SAMPLES) * fogDistance;
            sum += wisps(RayOrigin + ray * along + NoiseOrigin);
        }
        optical = mix(fogDistance, sum / float(WISP_SAMPLES) * fogDistance, FogSwirl);
    }
    // Only fog in front of the sampled terrain contributes. Foreground walls
    // remain clear; looking deeper into the arena increases attenuation naturally.
    float opacity = 1.0 - exp(-optical * FogDensity);
    fragColor = vec4(ArenaFogTint.rgb, opacity * ArenaFogTint.a);
}

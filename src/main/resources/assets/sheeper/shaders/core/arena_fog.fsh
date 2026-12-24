#version 150

uniform sampler2D SceneDepth;
// The scene's depth before the water is drawn; the same as SceneDepth where no sea is seen through.
uniform sampler2D SeaFloorDepth;
uniform mat4 InverseViewProjection;
uniform vec3 RayOrigin;
uniform vec3 FogCylinder;
uniform vec2 FogHeights;
uniform vec4 ArenaFogTint;
uniform float FogDensity;
// 0: vertical cylinder from FogCylinder and FogHeights; 1: axis-aligned box from FogBoxMin to FogBoxMax;
// 2: everything outside a smooth closed curve around FogCylinder.xy above FogHeights.x, fading out upwards from
// FogFade.x to FogFade.y; FogLimits adds fog that thickens below FogLimits.x over FogLimits.y blocks and above
// FogLimits.z over FogLimits.w blocks, everywhere, unless its ramp is 0. The curve's radius is r(t) = a0 + sum(ak cos kt + bk sin kt) for k = 1..4 with
// FogPolarA = (a0, a1, b1, a2), FogPolarB = (b2, a3, b3, a4), FogPolarC.x = b4; FogPolarC.yz bound the radius.
// Between FogRamp and FogEnd beyond the curve the fog closes up completely, so the end of the terrain stays hidden.
// If FogLimitClose > 0, the fog above and below also closes up completely between its ramp and FogLimitClose blocks
// beyond its limit. If FogShelterMax.x > FogShelterMin.x, no fog lies in the box between them.
// If FogTintBlend.y > FogTintBlend.x, the fog takes FogLowTint below FogTintBlend.x and blends into ArenaFogTint up to
// FogTintBlend.y. If FogHeights.y > FogHeights.x, it is the height of a clear sea's surface: rays ending there go on
// through the water to its floor in SeaFloorDepth, so the fog hides the sea floor's end.
// 3: a ground mist in the box from FogBoxMin to FogBoxMax of strength FogFade.x, full below FogLimits.x and thinning
// out to the share FogFade.y of it over FogLimits.y blocks above; from FogLimits.z it fades out to nothing over
// FogLimits.w blocks, unless that ramp is 0. FogSwirl makes it drift unevenly. If FogPolarC.z > 0, it lies only
// inside the closed curve of shape 2, fading out over EDGE_SOFTNESS blocks on either side of it.
// 4: a shaft of light: a horizontal disc of radius FogCylinder.z around FogCylinder.xy at FogHeights.y, shifted by
// FogBoxMin.xy per block it falls, from FogHeights.y down to FogHeights.x. It is densest along its axis; above the
// water's surface at FogBoxMin.z it stays even, below it fades over FogBoxMax.x blocks. The terrain's fog hides it
// from FogLimits.x to FogLimits.y blocks away. FogSwirl splits it into streaks along the light that drift slowly. The
// box between FogShelterMin and FogShelterMax stays clear as in shape 2.
uniform float FogVolumeShape;
uniform vec4 FogPolarA;
uniform vec4 FogPolarB;
uniform vec3 FogPolarC;
uniform vec2 FogFade;
uniform float FogRamp;
uniform float FogEnd;
uniform float FogLimitClose;
uniform vec3 FogShelterMin;
uniform vec3 FogShelterMax;
uniform vec4 FogLimits;
// Shape 2 under an open sky (x > 0.5): rays into the sky above the horizon keep its clouds, while the eye is above the
// height y; only the surface's end below the horizon and anything standing in the fog stay hidden.
uniform vec2 FogOpenSky;
uniform vec3 FogLowTint;
uniform vec2 FogTintBlend;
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
const int EDGE_SAMPLES = 48;
// How far the edge is sampled beyond its outermost radius; the fog is opaque well before.
const float EDGE_REACH = 48.0;
// Fog density beyond FogEnd relative to the full fog: opaque within a block.
const float END_DENSITY = 20.0;
// How far rays are sampled when fog also closes in above and below.
const float LIMIT_REACH = 256.0;
// How far from a sea's surface a ray's end still counts as on it: less than to a block top just above the water.
const float SURFACE_TOLERANCE = 0.05;
const int LAYER_SAMPLES = 32;
const float EDGE_SOFTNESS = 2.0;
const int SHAFT_SAMPLES = 24;
// Over this rise of a unit ray above the horizon (about fifteen degrees) the open sky's fog fades out: the colours of
// the sea or the quicksand reach on to the horizon and run out into the sky above it without an edge.
const float HORIZON_BAND = 0.26;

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

bool sheltered(vec3 position) {
    return FogShelterMax.x > FogShelterMin.x && all(greaterThanEqual(position, FogShelterMin))
            && all(lessThanEqual(position, FogShelterMax));
}

float edgeRadius(vec2 p) {
    float t = atan(p.y, p.x);
    vec2 one = vec2(cos(t), sin(t));
    // Multiple angles by rotation keep the trigonometry to one sine and cosine.
    vec2 two = vec2(one.x * one.x - one.y * one.y, 2.0 * one.x * one.y);
    vec2 three = vec2(two.x * one.x - two.y * one.y, two.x * one.y + two.y * one.x);
    vec2 four = vec2(two.x * two.x - two.y * two.y, 2.0 * two.x * two.y);
    return FogPolarA.x + FogPolarA.y * one.x + FogPolarA.z * one.y + FogPolarA.w * two.x + FogPolarB.x * two.y
            + FogPolarB.y * three.x + FogPolarB.z * three.y + FogPolarB.w * four.x + FogPolarC.x * four.y;
}

// Distance along the ray where it leaves a circle around the origin of the given radius, or -1 if it stays inside.
float circleExit(vec2 origin, vec2 direction, float radius) {
    float a = dot(direction, direction);
    if (a < 0.000001) return -1.0;
    float b = dot(origin, direction);
    float c = dot(origin, origin) - radius * radius;
    float discriminant = b * b - a * c;
    if (discriminant < 0.0) return -1.0;
    return (-b + sqrt(discriminant)) / a;
}

// Thins out noticeably right from the start and runs out flat at the top, so neither end shows as an edge.
float edgeFade(float y) {
    float remaining = 1.0 - clamp((y - FogFade.x) / (FogFade.y - FogFade.x), 0.0, 1.0);
    return remaining * remaining;
}

// Where a ray runs through the box from FogBoxMin to FogBoxMax: (enter, exit), empty if exit <= enter.
vec2 boxSpan(vec3 ray) {
    // Slab intersection; near-zero components get a tiny signed value instead of dividing by zero.
    vec3 safe = mix(vec3(0.000001), vec3(-0.000001), lessThan(ray, vec3(0.0)));
    vec3 inverse = 1.0 / mix(ray, safe, lessThan(abs(ray), vec3(0.000001)));
    vec3 near = (FogBoxMin - RayOrigin) * inverse;
    vec3 far = (FogBoxMax - RayOrigin) * inverse;
    vec3 low = min(near, far);
    vec3 high = max(near, far);
    return vec2(max(max(low.x, low.y), low.z), min(min(high.x, high.y), high.z));
}

// Relative brightness of the streaks across a shaft of light, constant along it; averages about 1.
float streaks(vec2 across) {
    float n = 0.65 * noise(vec3(across * 0.55, FogTime * 0.25)) + 0.35 * noise(vec3(across * 1.4 + 7.0, FogTime * 0.5));
    return 0.15 + 2.8 * n * n;
}

// Relative density of large, slowly drifting banks; averages about 1.
float banks(vec3 p) {
    vec3 q = p * vec3(0.08, 0.25, 0.08) + vec3(FogTime * 0.03, 0.0, FogTime * 0.02);
    return 0.3 + 1.4 * (0.7 * noise(q) + 0.3 * noise(q * 2.7));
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

    if (FogVolumeShape > 3.5) {
        vec2 shift = FogBoxMin.xy;
        float top = FogHeights.y;
        // Shifted back along the light, every point of the shaft lies in the disc at its top; so does the ray.
        vec2 origin = RayOrigin.xz - FogCylinder.xy - shift * (top - RayOrigin.y);
        vec2 direction = ray.xz + shift * ray.y;
        float low = 0.0;
        float high = distance;
        float a = dot(direction, direction);
        float c = dot(origin, origin) - FogCylinder.z * FogCylinder.z;
        if (a < 0.000001) {
            if (c > 0.0) discard;
        } else {
            float b = dot(origin, direction);
            float discriminant = b * b - a * c;
            if (discriminant < 0.0) discard;
            float root = sqrt(discriminant);
            low = max(low, (-b - root) / a);
            high = min(high, (-b + root) / a);
        }
        if (abs(ray.y) < 0.000001) {
            if (RayOrigin.y < FogHeights.x || RayOrigin.y > FogHeights.y) discard;
        } else {
            vec2 vertical = (FogHeights - RayOrigin.y) / ray.y;
            low = max(low, min(vertical.x, vertical.y));
            high = min(high, max(vertical.x, vertical.y));
        }
        high = min(high, FogLimits.y);
        if (high <= low) discard;
        float stepLength = (high - low) / float(SHAFT_SAMPLES);
        float jitter = hash(vec3(texCoord * 4096.0, 13.0));
        float optical = 0.0;
        for (int i = 0; i < SHAFT_SAMPLES; i++) {
            float along = low + (float(i) + jitter) * stepLength;
            vec3 position = RayOrigin + ray * along;
            if (sheltered(position)) continue;
            vec2 across = position.xz - FogCylinder.xy - shift * (top - position.y);
            float edge = 1.0 - min(1.0, dot(across, across) / (FogCylinder.z * FogCylinder.z));
            float light = edge * edge;
            float below = FogBoxMin.z - position.y;
            if (below > 0.0) {
                light *= exp(-below / FogBoxMax.x);
            }
            if (FogSwirl > 0.0) {
                light *= mix(1.0, streaks(across), FogSwirl);
            }
            light *= 1.0 - smoothstep(FogLimits.x, FogLimits.y, along);
            optical += stepLength * light;
        }
        if (optical <= 0.0) discard;
        float opacity = 1.0 - exp(-optical * FogDensity);
        fragColor = vec4(ArenaFogTint.rgb, opacity * ArenaFogTint.a);
        return;
    } else if (FogVolumeShape > 2.5) {
        vec2 span = boxSpan(ray);
        float low = max(0.0, span.x);
        float high = min(min(distance, span.y), LIMIT_REACH);
        if (high <= low) discard;
        float stepLength = (high - low) / float(LAYER_SAMPLES);
        float jitter = hash(vec3(texCoord * 4096.0, 11.0));
        float optical = 0.0;
        for (int i = 0; i < LAYER_SAMPLES; i++) {
            vec3 position = RayOrigin + ray * (low + (float(i) + jitter) * stepLength);
            float fog = FogFade.x * mix(1.0, FogFade.y, smoothstep(FogLimits.x, FogLimits.x + FogLimits.y, position.y));
            if (FogLimits.w > 0.0) {
                fog *= 1.0 - smoothstep(FogLimits.z, FogLimits.z + FogLimits.w, position.y);
            }
            if (FogSwirl > 0.0) {
                fog *= mix(1.0, banks(position + NoiseOrigin), FogSwirl);
            }
            if (FogPolarC.z > 0.0) {
                vec2 around = position.xz - FogCylinder.xy;
                fog *= 1.0 - smoothstep(-EDGE_SOFTNESS, EDGE_SOFTNESS, length(around) - edgeRadius(around));
            }
            optical += stepLength * fog;
        }
        if (optical <= 0.0) discard;
        float opacity = 1.0 - exp(-optical * FogDensity);
        fragColor = vec4(ArenaFogTint.rgb, opacity * ArenaFogTint.a);
        return;
    } else if (FogVolumeShape > 1.5) {
        // Clip to the band between the floor and the top of the fade.
        float low = 0.0;
        float high = distance;
        if (FogHeights.y > FogHeights.x && ray.y < 0.0
                && abs(RayOrigin.y + ray.y * distance - FogHeights.y) < SURFACE_TOLERANCE) {
            vec4 floorPoint = InverseViewProjection
                    * vec4(texCoord * 2.0 - 1.0, texture(SeaFloorDepth, texCoord).r * 2.0 - 1.0, 1.0);
            high = max(high, length(floorPoint.xyz / floorPoint.w - RayOrigin));
        }
        if (abs(ray.y) < 0.000001) {
            if (RayOrigin.y < FogHeights.x || RayOrigin.y > FogFade.y) discard;
        } else {
            vec2 vertical = (vec2(FogHeights.x, FogFade.y) - RayOrigin.y) / ray.y;
            low = max(low, min(vertical.x, vertical.y));
            high = min(high, max(vertical.x, vertical.y));
        }
        vec2 origin = RayOrigin.xz - FogCylinder.xy;
        bool limited = FogLimits.y > 0.0 || FogLimits.w > 0.0;
        if (limited) {
            // Fog above and below reaches over the interior too.
            high = min(high, LIMIT_REACH);
        } else {
            // Inside the innermost radius there is no fog; beyond the outermost one the fog is opaque soon.
            if (length(origin) < FogPolarC.y) {
                low = max(low, circleExit(origin, ray.xz, FogPolarC.y));
            }
            float outer = circleExit(origin, ray.xz, FogPolarC.z);
            high = min(high, max(outer, 0.0) + EDGE_REACH);
        }
        if (high <= low) discard;
        float stepLength = (high - low) / float(EDGE_SAMPLES);
        // A per-pixel offset turns the sampling's banding into fine noise.
        float jitter = hash(vec3(texCoord * 4096.0, 7.0));
        float optical = 0.0;
        vec3 color = vec3(0.0);
        bool blended = FogTintBlend.y > FogTintBlend.x;
        for (int i = 0; i < EDGE_SAMPLES; i++) {
            float along = low + (float(i) + jitter) * stepLength;
            vec3 position = RayOrigin + ray * along;
            vec2 offset = position.xz - FogCylinder.xy;
            // The fog thickens from nothing at the edge, so its start is not seen as a wall.
            float beyond = length(offset) - edgeRadius(offset);
            float fog = beyond > 0.0 ? (smoothstep(0.0, FogRamp, beyond)
                    + smoothstep(FogRamp, FogEnd, beyond) * END_DENSITY) * edgeFade(position.y) : 0.0;
            if (FogLimits.y > 0.0) {
                float below = FogLimits.x - position.y;
                float closed = FogLimitClose > FogLimits.y
                        ? smoothstep(FogLimits.y, FogLimitClose, below) * END_DENSITY : 0.0;
                fog = max(fog, smoothstep(0.0, FogLimits.y, below) + closed);
            }
            if (FogLimits.w > 0.0) {
                float above = position.y - FogLimits.z;
                float closed = FogLimitClose > FogLimits.w
                        ? smoothstep(FogLimits.w, FogLimitClose, above) * END_DENSITY : 0.0;
                fog = max(fog, smoothstep(0.0, FogLimits.w, above) + closed);
            }
            if (sheltered(position)) {
                fog = 0.0;
            }
            optical += stepLength * fog;
            if (blended) {
                // Each sample's colour counts by its share of the fog along the ray.
                color += stepLength * fog * mix(FogLowTint, ArenaFogTint.rgb,
                        smoothstep(FogTintBlend.x, FogTintBlend.y, position.y));
            }
        }
        if (FogOpenSky.x > 0.5 && RayOrigin.y > FogOpenSky.y && depth >= 1.0) {
            // Nothing but sky lies behind: the world's end lies below the horizon, where the fog stays. The colour sum
            // thins alike, so its average stays.
            float open = 1.0 - smoothstep(0.0, HORIZON_BAND, ray.y);
            optical *= open;
            color *= open;
        }
        if (optical <= 0.0) discard;
        float opacity = 1.0 - exp(-optical * FogDensity);
        fragColor = vec4(blended ? color / optical : ArenaFogTint.rgb, opacity * ArenaFogTint.a);
        return;
    } else if (FogVolumeShape > 0.5) {
        vec2 span = boxSpan(ray);
        enter = max(enter, span.x);
        exit = min(exit, span.y);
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

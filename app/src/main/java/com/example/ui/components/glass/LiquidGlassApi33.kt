package com.example.ui.components.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * Isolated Android 13+ (API 33+) AGSL RuntimeShader & RenderEffect implementation.
 *
 * Kept strictly in its own class so Android 7–12 (API 24–32, including Android 10 / API 29)
 * NEVER class-loads or bytecode-verifies `android.graphics.RuntimeShader` or
 * `android.graphics.RenderEffect`, preventing `VerifyError` / `NoClassDefFoundError` crashes.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal object LiquidGlassApi33 {

    private const val LIQUID_GLASS_STUDIO_AGSL = """
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uBezelWidth;
uniform float uFresnelIntensity;
uniform float uFresnelPower;
uniform float uGlareIntensity;
uniform float uGlareAngleRad;
uniform float uDispersion;
uniform float uPressBoost;
uniform float uSelectBoost;
uniform float2 uLightPos;
uniform float uMotionEnergy;
uniform float2 uTouchPos;
uniform float uHasTouch;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float2 calcNormal(float2 p, float2 b, float r) {
    float eps = 1.0;
    float dx = sdRoundedBox(p + float2(eps, 0.0), b, r) - sdRoundedBox(p - float2(eps, 0.0), b, r);
    float dy = sdRoundedBox(p + float2(0.0, eps), b, r) - sdRoundedBox(p - float2(0.0, eps), b, r);
    float2 g = float2(dx, dy);
    float len = max(length(g), 0.0001);
    return g / len;
}

half4 main(float2 fragCoord) {
    float2 safeSize = max(uSize, float2(2.0));
    float2 halfSize = safeSize * 0.5;
    float2 p = fragCoord - halfSize;
    float r = min(uCornerRadius, min(halfSize.x, halfSize.y));

    float d = sdRoundedBox(p, halfSize, r);
    float inside = 1.0 - smoothstep(-1.25, 0.35, d);
    if (inside <= 0.001) {
        return half4(0.0);
    }

    float distFromEdge = max(-d, 0.0);
    float bezel = max(uBezelWidth, 3.0);
    float edgeT = clamp(1.0 - (distFromEdge / bezel), 0.0, 1.0);

    float2 n = calcNormal(p, halfSize, r);

    // Localized radial falloff around the exact finger hit area (fades smoothly across the rest of the button)
    float2 touchOrigin = mix(halfSize, uTouchPos, uHasTouch);
    float hitRadius = max(min(safeSize.x, safeSize.y) * 0.92, max(safeSize.x, safeSize.y) * 0.34);
    float2 hitDelta = (fragCoord - touchOrigin) / max(hitRadius, 22.0);
    float hitDistSq = dot(hitDelta, hitDelta);
    float hitCore = exp(-hitDistSq * 3.2);
    float hitSoft = exp(-hitDistSq * 1.15);
    float localizedPress = uPressBoost * hitSoft;

    // Effective local activation: selected state illuminates subtly across rim, press illuminates strictly around hit area
    float localActive = clamp(max(uSelectBoost, localizedPress), 0.0, 1.0);
    float activeMotion = uMotionEnergy * uSelectBoost;
    float2 activeLight = uLightPos * uSelectBoost;
    float2 pressDir = normalize(touchOrigin - halfSize + float2(0.001, -0.001));
    float2 lightDir = normalize(
        float2(cos(uGlareAngleRad), sin(uGlareAngleRad)) +
        activeLight * 0.52 +
        pressDir * (0.45 * localizedPress)
    );
    float focusBoost = 1.0 + uSelectBoost * 0.30 + activeMotion * 0.35 + localizedPress * 0.65;

    // 1. Crisp monochrome Fresnel rim (localized brightening near hit point)
    float fresnel = pow(edgeT, uFresnelPower) * uFresnelIntensity * (1.0 + 0.22 * uSelectBoost + 0.55 * localizedPress);

    // 2. Dual-arc specular glare (resting static; intensifies right around hit area on press)
    float glareAlign = dot(n, lightDir);
    float primaryGlare = pow(max(glareAlign, 0.0), 2.7) * pow(edgeT, 1.45);
    float opposingGlare = pow(max(-glareAlign, 0.0), 3.4) * pow(edgeT, 2.0) * 0.38;
    float glare = (primaryGlare + opposingGlare) * uGlareIntensity * focusBoost;

    // 3. 3-channel RGB chromatic aberration localized around the touch hit area (or rim when selected)
    float3 chromatic = float3(0.0);
    if (localActive > 0.008) {
        float caShift = (1.8 + 2.2 * localActive + 1.4 * uPressBoost * hitCore) * uDispersion;
        float2 shiftVec = normalize(n * 0.78 + lightDir * 0.22);
        float2 orthoVec = float2(-shiftVec.y, shiftVec.x);

        float dR = sdRoundedBox(p + shiftVec * caShift, halfSize, r);
        float dG = sdRoundedBox(p + orthoVec * (caShift * 0.45), halfSize, r);
        float dB = sdRoundedBox(p - shiftVec * caShift, halfSize, r);

        float rimR = smoothstep(bezel * 0.85, 0.2, max(-dR, 0.0)) * smoothstep(-0.8, 0.5, -dR);
        float rimG = smoothstep(bezel * 0.72, 0.2, max(-dG, 0.0)) * smoothstep(-0.8, 0.5, -dG);
        float rimB = smoothstep(bezel * 0.85, 0.2, max(-dB, 0.0)) * smoothstep(-0.8, 0.5, -dB);

        float spectralAxis = dot(n, normalize(float2(0.74, -0.67) + activeLight * 0.40));
        float rWeight = 0.55 + 0.45 * max(spectralAxis, 0.0);
        float gWeight = 0.42 + 0.58 * (1.0 - abs(spectralAxis));
        float bWeight = 0.55 + 0.45 * max(-spectralAxis, 0.0);

        float caBand = pow(edgeT, 1.15) * (0.55 + 0.45 * abs(glareAlign));
        float caStrength = localActive * uDispersion * (0.72 + 0.55 * localizedPress);

        float3 redChannel = float3(1.00, 0.16, 0.30) * (rimR * rWeight);
        float3 greenChannel = float3(0.16, 1.00, 0.54) * (rimG * gWeight * 0.74);
        float3 blueChannel = float3(0.18, 0.64, 1.00) * (rimB * bWeight);
        chromatic = (redChannel + greenChannel + blueChannel) * caBand * caStrength;
    }

    // 4. Touch-localized internal light bloom (bright at finger hit point, fades smoothly across rest of button)
    float pressGlow = uPressBoost * (0.34 * hitCore + 0.14 * hitSoft);
    float3 pressTint = float3(1.0, 0.99, 0.98) * pressGlow;

    // Subtle moving internal caustic ONLY for selected chips/tabs
    float selectCaustic = 0.0;
    if (uSelectBoost > 0.01) {
        float2 lightCenter = activeLight * halfSize * 0.70;
        float2 rel = (p - lightCenter) / max(halfSize, float2(1.0));
        float lightDist = length(rel * float2(0.75, 1.25));
        selectCaustic = exp(-lightDist * lightDist * 2.2) * uSelectBoost * (0.07 + 0.10 * activeMotion);
    }

    // 5. Calm curved top dome sheen + razor glass hairline (never blasts whole button on press)
    float topDome = smoothstep(0.55, -0.95, p.y / max(halfSize.y, 1.0)) * 0.055 * (1.0 + 0.18 * uSelectBoost);
    float hairline = smoothstep(2.0, 0.35, distFromEdge) * (0.18 + 0.22 * max(glareAlign, 0.0) + 0.34 * localizedPress);

    float3 whiteSpec = float3(1.0) * (fresnel * 0.52 + glare + topDome + hairline + selectCaustic);
    float3 rgb = whiteSpec + chromatic + pressTint;
    float alpha = clamp(
        (fresnel * 0.44 + glare * 0.70 + topDome + hairline + pressGlow * 0.92 + selectCaustic * 0.8 + length(chromatic) * 0.85) * inside,
        0.0,
        0.96
    );
    return half4(half3(rgb * alpha), half(alpha));
}
"""

    private const val LIQUID_GLASS_LENS_DISTORTION_AGSL = """
uniform shader uBackdrop;
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uRefractionStrength;
uniform float uChromaticSplit;
uniform float uActiveFocus;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float2 calcNormal(float2 p, float2 b, float r) {
    float eps = 1.0;
    float dx = sdRoundedBox(p + float2(eps, 0.0), b, r) - sdRoundedBox(p - float2(eps, 0.0), b, r);
    float dy = sdRoundedBox(p + float2(0.0, eps), b, r) - sdRoundedBox(p - float2(0.0, eps), b, r);
    float2 g = float2(dx, dy);
    return g / max(length(g), 0.0001);
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(uSize * 0.5, float2(1.0));
    float2 p = fragCoord - halfSize;
    float r = min(uCornerRadius, min(halfSize.x, halfSize.y));

    float d = sdRoundedBox(p, halfSize, r);
    float distFromEdge = max(-d, 0.0);
    float bezel = max(min(halfSize.x, halfSize.y) * 0.56, 9.0);
    float edgeT = clamp(1.0 - (distFromEdge / bezel), 0.0, 1.0);

    float2 n = calcNormal(p, halfSize, r);

    // Optical convex lens magnification across the center + curved bezel meniscus bending
    float2 centerLens = -p * (0.068 + 0.032 * uActiveFocus) * uRefractionStrength;
    float meniscusCurve = pow(edgeT, 1.65) * (11.5 + 6.5 * uActiveFocus) * uRefractionStrength;
    float2 sampleBase = clamp(fragCoord + centerLens - n * meniscusCurve, float2(1.0), uSize - float2(1.0));

    // Real chromatic aberration on the refracted background elements (vivid when selected/touched)
    float caPx = (0.55 + 4.4 * uActiveFocus) * uChromaticSplit * (0.28 + 0.72 * edgeT);
    float2 uvR = clamp(sampleBase + n * caPx, float2(1.0), uSize - float2(1.0));
    float2 uvG = sampleBase;
    float2 uvB = clamp(sampleBase - n * caPx, float2(1.0), uSize - float2(1.0));

    half4 cR = uBackdrop.eval(uvR);
    half4 cG = uBackdrop.eval(uvG);
    half4 cB = uBackdrop.eval(uvB);

    return half4(cR.r, cG.g, cB.b, cG.a);
}
"""

    fun createBevelShaderHandle(): LiquidGlassBevelShaderHandle {
        val shader = RuntimeShader(LIQUID_GLASS_STUDIO_AGSL)
        return object : LiquidGlassBevelShaderHandle {
            override fun buildBrush(
                width: Float,
                height: Float,
                cornerRadiusPx: Float,
                bezelPx: Float,
                fresnelIntensity: Float,
                fresnelPower: Float,
                glareIntensity: Float,
                glareAngleRad: Float,
                dispersionStrength: Float,
                pressBoost: Float,
                selectBoost: Float,
                lightX: Float,
                lightY: Float,
                motionEnergy: Float,
                touchX: Float,
                touchY: Float,
                hasTouch: Float
            ): Brush {
                shader.setFloatUniform("uSize", width, height)
                shader.setFloatUniform("uCornerRadius", cornerRadiusPx)
                shader.setFloatUniform("uBezelWidth", bezelPx)
                shader.setFloatUniform("uFresnelIntensity", fresnelIntensity)
                shader.setFloatUniform("uFresnelPower", fresnelPower)
                shader.setFloatUniform("uGlareIntensity", glareIntensity)
                shader.setFloatUniform("uGlareAngleRad", glareAngleRad)
                shader.setFloatUniform("uDispersion", dispersionStrength)
                shader.setFloatUniform("uPressBoost", pressBoost)
                shader.setFloatUniform("uSelectBoost", selectBoost)
                shader.setFloatUniform("uLightPos", lightX, lightY)
                shader.setFloatUniform("uMotionEnergy", motionEnergy)
                shader.setFloatUniform("uTouchPos", touchX, touchY)
                shader.setFloatUniform("uHasTouch", hasTouch)
                return ShaderBrush(shader)
            }
        }
    }

    fun createLensShaderHandle(): LiquidGlassLensShaderHandle {
        val shader = RuntimeShader(LIQUID_GLASS_LENS_DISTORTION_AGSL)
        return object : LiquidGlassLensShaderHandle {
            override fun buildRenderEffect(
                width: Float,
                height: Float,
                cornerRadiusPx: Float,
                refractionStrength: Float,
                chromaticSplit: Float,
                activeFocus: Float
            ): androidx.compose.ui.graphics.RenderEffect {
                shader.setFloatUniform("uSize", width, height)
                shader.setFloatUniform("uCornerRadius", cornerRadiusPx)
                shader.setFloatUniform("uRefractionStrength", refractionStrength)
                shader.setFloatUniform("uChromaticSplit", chromaticSplit)
                shader.setFloatUniform("uActiveFocus", activeFocus)
                return RenderEffect.createRuntimeShaderEffect(shader, "uBackdrop").asComposeRenderEffect()
            }
        }
    }
}

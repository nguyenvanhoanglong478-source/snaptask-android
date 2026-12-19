package com.snaptask.app.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import kotlin.math.min

/**
 * iPhone-style AGSL Liquid Glass optical shader (Android 13+ / API 33+).
 *
 * Key optical behaviors matching the approved interactive prototype (30px bend / 28% rim band):
 * 1. Calm, crystal-clear glass center (~1.6% subtle convex magnification) so labels stay crisp.
 * 2. Snell-style light bending concentrated tightly along the curved outer meniscus lip,
 *    automatically size-clamped (`min(refractionPx, minDim * 0.28)`) so tiny camera pills never tear.
 * 3. Subtle chromatic RGB dispersion strictly on the curved perimeter + inner caustic gleam +
 *    whisper-thin Fresnel rim catchlight.
 * 4. Fingertip-centered radial liquid ripple & luminous bloom during water-droplet presses.
 */
private const val LIQUID_GLASS_AGSL_SHADER = """
    uniform shader backdrop;
    uniform float2 glassOrigin;
    uniform float2 glassSize;
    uniform float2 bufferSize;
    uniform float cornerRadius;
    uniform float refractionPx;
    uniform float dispersionPx;
    uniform float rimRatio;
    uniform float minRimPx;
    uniform float maxRimPx;
    uniform float4 tintColor;
    uniform float vibrancy;
    uniform float rimStrength;
    uniform float edgeShadowStrength;
    uniform float isDark;
    uniform float rimAaEnabled;

    float sdRoundedBox(float2 p, float2 halfBox, float r) {
        float2 q = abs(p) - halfBox + float2(r);
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    half4 main(float2 fragCoord) {
        float2 localPos = fragCoord - glassOrigin;
        float2 halfBox = max(glassSize * 0.5, float2(1.0));
        float r = clamp(cornerRadius, 1.0, min(halfBox.x, halfBox.y));
        float2 p = localPos - halfBox;

        float2 minCoord = float2(0.5);
        float2 maxCoord = max(bufferSize - float2(0.5), minCoord);
        float2 clampedFrag = clamp(fragCoord, minCoord, maxCoord);

        float d = sdRoundedBox(p, halfBox, r);
        if (d > 1.5) {
            return backdrop.eval(clampedFrag);
        }

        float eps = 1.25;
        float gx = sdRoundedBox(p + float2(eps, 0.0), halfBox, r) - sdRoundedBox(p - float2(eps, 0.0), halfBox, r);
        float gy = sdRoundedBox(p + float2(0.0, eps), halfBox, r) - sdRoundedBox(p - float2(0.0, eps), halfBox, r);
        float2 g = float2(gx, gy);
        float gLen = length(g);
        float2 normal = gLen > 1e-4 ? (g / gLen) : float2(0.0, -1.0);

        // Rim-focused curved glass meniscus (28% band clamped cleanly by display density)
        float minDim = min(glassSize.x, glassSize.y);
        float rimBand = clamp(minDim * rimRatio, minRimPx, maxRimPx);
        float innerDist = max(-d, 0.0);
        float t = clamp(innerDist / max(rimBand, 1.0), 0.0, 1.0);
        float domeAngle = max(1.0 - t, 1e-4);
        float rimCurve = pow(domeAngle, 2.25);
        float meniscusBend = rimCurve * (0.65 + 0.55 * sin(domeAngle * 1.5707));

        // Size-adaptive displacement clamp prevents tearing on small 32dp camera pills
        float safeRefract = min(refractionPx, minDim * 0.28);

        float2 refractShift = -normal * (safeRefract * meniscusBend);
        // Keep 0-blur glass interior 1:1 pixel-aligned (no sub-pixel bilinear softening from centerMag)
        float centerMagStrength = rimAaEnabled > 0.5 ? 0.0 : 0.016;
        float2 centerMag = -p * (centerMagStrength * (1.0 - rimCurve));
        float2 samplePos = clamp(fragCoord + refractShift + centerMag, minCoord, maxCoord);

        // Edge-only prismatic RGB chromatic dispersion along curved rim lip.
        // For 0-blur glass (rimAaEnabled > 0.5), apply tight 4-tap Rotated Grid SS (RGSS)
        // strictly along the outer curved perimeter (rimCurve > 0.22) so the interior and mid-rim
        // stay 1-tap razor-sharp while outer rim compression stays free of jaggies.
        float safeDisp = min(dispersionPx, safeRefract * 0.16);
        float dispMag = safeDisp * pow(domeAngle, 2.75);
        float2 dispVec = normal * dispMag;

        float3 refracted;
        if (rimAaEnabled > 0.5 && rimCurve > 0.22) {
            float aaRamp = smoothstep(0.22, 0.48, rimCurve);
            float2 tangent = float2(-normal.y, normal.x);
            float rimCompress = safeRefract / max(rimBand, 1.0);
            float stepN = clamp(0.45 + rimCompress * 1.25 * rimCurve, 0.45, 1.75) * aaRamp;
            float stepT = mix(0.40, 0.80, rimCurve) * aaRamp;

            float2 o0 = tangent * (-0.375 * stepT) + normal * (-0.125 * stepN);
            float2 o1 = tangent * ( 0.125 * stepT) + normal * (-0.375 * stepN);
            float2 o2 = tangent * ( 0.375 * stepT) + normal * ( 0.125 * stepN);
            float2 o3 = tangent * (-0.125 * stepT) + normal * ( 0.375 * stepN);

            if (dispMag > 0.15) {
                float2 rPos = samplePos + dispVec;
                float2 bPos = samplePos - dispVec;
                float rCh = (
                    float(backdrop.eval(clamp(rPos + o0, minCoord, maxCoord)).r) +
                    float(backdrop.eval(clamp(rPos + o1, minCoord, maxCoord)).r) +
                    float(backdrop.eval(clamp(rPos + o2, minCoord, maxCoord)).r) +
                    float(backdrop.eval(clamp(rPos + o3, minCoord, maxCoord)).r)
                ) * 0.25;
                float gCh = (
                    float(backdrop.eval(clamp(samplePos + o0, minCoord, maxCoord)).g) +
                    float(backdrop.eval(clamp(samplePos + o1, minCoord, maxCoord)).g) +
                    float(backdrop.eval(clamp(samplePos + o2, minCoord, maxCoord)).g) +
                    float(backdrop.eval(clamp(samplePos + o3, minCoord, maxCoord)).g)
                ) * 0.25;
                float bCh = (
                    float(backdrop.eval(clamp(bPos + o0, minCoord, maxCoord)).b) +
                    float(backdrop.eval(clamp(bPos + o1, minCoord, maxCoord)).b) +
                    float(backdrop.eval(clamp(bPos + o2, minCoord, maxCoord)).b) +
                    float(backdrop.eval(clamp(bPos + o3, minCoord, maxCoord)).b)
                ) * 0.25;
                refracted = float3(rCh, gCh, bCh);
            } else {
                float3 c0 = float3(backdrop.eval(clamp(samplePos + o0, minCoord, maxCoord)).rgb);
                float3 c1 = float3(backdrop.eval(clamp(samplePos + o1, minCoord, maxCoord)).rgb);
                float3 c2 = float3(backdrop.eval(clamp(samplePos + o2, minCoord, maxCoord)).rgb);
                float3 c3 = float3(backdrop.eval(clamp(samplePos + o3, minCoord, maxCoord)).rgb);
                refracted = (c0 + c1 + c2 + c3) * 0.25;
            }
        } else if (dispMag > 0.15) {
            float rCh = float(backdrop.eval(clamp(samplePos + dispVec, minCoord, maxCoord)).r);
            float gCh = float(backdrop.eval(samplePos).g);
            float bCh = float(backdrop.eval(clamp(samplePos - dispVec, minCoord, maxCoord)).b);
            refracted = float3(rCh, gCh, bCh);
        } else {
            refracted = float3(backdrop.eval(samplePos).rgb);
        }

        float luma = dot(refracted, float3(0.299, 0.587, 0.114));
        refracted = clamp(mix(float3(luma), refracted, vibrancy), 0.0, 1.0);

        // Thinner glass lip near curved outer perimeter reveals bent refracted light even on rich Accent glass
        float bodyTintAlpha = tintColor.a * mix(0.76, 1.0, t);
        float3 glassBody = mix(refracted, tintColor.rgb, bodyTintAlpha);

        // Soft anti-aliased outer optical depth contour (strictly monotonic smoothstep edge0 < edge1)
        float outerContour = 1.0 - smoothstep(0.0, 2.4, innerDist);
        float contourFactor = isDark > 0.5 ? 0.78 : 0.88;
        glassBody = mix(glassBody, glassBody * contourFactor, outerContour * edgeShadowStrength);

        // iPhone curved-edge Fresnel catchlight + soft inner caustic bounce (Nyquist-safe >= 1.25px outer ramp)
        float topLeftLight = pow(max(dot(normal, normalize(float2(-0.56, -0.83))), 1e-4), 1.9);
        float botRightLight = pow(max(dot(normal, normalize(float2(0.52, 0.85))), 1e-4), 2.2);
        float edgeBand = (1.0 - smoothstep(1.15, 3.20, innerDist)) * smoothstep(0.0, 1.35, innerDist);
        float causticOuter = max(rimBand * 0.85, 3.6);
        float innerCaustic = (1.0 - smoothstep(1.8, causticOuter, innerDist)) * smoothstep(0.8, 3.0, innerDist);

        float rimGlow = edgeBand * (0.16 + 0.66 * topLeftLight + 0.44 * botRightLight)
            + innerCaustic * (0.06 + 0.18 * topLeftLight + 0.14 * botRightLight);

        float topMeniscus = pow(max(1e-4, 1.0 - (localPos.y / max(glassSize.y * 0.45, 1.0))), 2.8) * 0.085;

        float3 finalRgb = clamp(
            glassBody
                + float3(rimGlow * rimStrength)
                + float3(topMeniscus),
            0.0,
            1.0
        );

        // Smooth sub-pixel coverage blend around d = 0 prevents stair-stepping along clipped curves
        float glassMask = 1.0 - smoothstep(-0.75, 0.75, d);
        if (glassMask < 0.999) {
            float3 outsideRgb = float3(backdrop.eval(clampedFrag).rgb);
            finalRgb = mix(outsideRgb, finalRgb, glassMask);
        }

        return half4(finalRgb, 1.0);
    }
"""

internal data class AgslEffectKey(
    val spec: LiquidGlassSpec,
    val blurBucket: Int,
    val originPx: Int,
    val widthPx: Int,
    val heightPx: Int,
    val bufferW: Int,
    val bufferH: Int,
    val cornerRadiusBucket: Int,
    val densityBucket: Int,
    val isDark: Boolean
)

internal class CachedRenderEffectHolder {
    var agslKey: AgslEffectKey? = null
    var agslEffect: ComposeRenderEffect? = null
    var blurPxCached: Float = -1f
    var blurEffect: ComposeRenderEffect? = null
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun createImmutableAgslLiquidGlassEffect(
    spec: LiquidGlassSpec,
    blurPx: Float,
    density: Float,
    isDark: Boolean,
    originPx: Float,
    widthPx: Float,
    heightPx: Float,
    bufferW: Float,
    bufferH: Float,
    cornerRadiusPx: Float
): ComposeRenderEffect? = runCatching {
    val shader = RuntimeShader(LIQUID_GLASS_AGSL_SHADER)
    val densityScale = (density / 2.0f).coerceIn(0.85f, 1.85f)
    shader.setFloatUniform("glassOrigin", originPx, originPx)
    shader.setFloatUniform("glassSize", widthPx, heightPx)
    shader.setFloatUniform("bufferSize", bufferW, bufferH)
    shader.setFloatUniform("cornerRadius", cornerRadiusPx)
    shader.setFloatUniform("refractionPx", spec.refractionPx * densityScale)
    shader.setFloatUniform("dispersionPx", spec.dispersionPx * densityScale)
    shader.setFloatUniform("rimRatio", spec.rimRatio)
    shader.setFloatUniform("minRimPx", 6.5f * density)
    shader.setFloatUniform("maxRimPx", 15.0f * density)
    shader.setFloatUniform(
        "tintColor",
        spec.tintColor.red,
        spec.tintColor.green,
        spec.tintColor.blue,
        spec.tintColor.alpha
    )
    shader.setFloatUniform("vibrancy", spec.vibrancy)
    shader.setFloatUniform("rimStrength", spec.rimStrength)
    shader.setFloatUniform("edgeShadowStrength", spec.edgeShadowStrength)
    shader.setFloatUniform("isDark", if (isDark) 1f else 0f)
    shader.setFloatUniform(
        "rimAaEnabled",
        if (LiquidGlassSafety.needsRimAntialiasing(blurPx)) 1f else 0f
    )

    val refractionEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "backdrop")
    if (!LiquidGlassSafety.needsBlur(blurPx)) {
        // Zero-blur glass: the shader samples the sharp backdrop directly.
        refractionEffect.asComposeRenderEffect()
    } else {
        val safeBlur = blurPx.coerceIn(1.0f, 22.0f)
        val blurEffect = AndroidRenderEffect.createBlurEffect(
            safeBlur,
            safeBlur,
            Shader.TileMode.CLAMP
        )
        AndroidRenderEffect.createChainEffect(refractionEffect, blurEffect).asComposeRenderEffect()
    }
}.getOrNull()

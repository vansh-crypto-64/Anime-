package com.example.shader

import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import com.example.model.AnimeFilterConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

@UnstableApi
abstract class BaseQuadAnimeShaderProgram(
    useHdr: Boolean,
    fragmentShaderSource: String,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    protected var programId: Int = 0
    private var positionHandle: Int = -1
    private var texCoordHandle: Int = -1
    private var samplerHandle: Int = -1
    protected var texelSizeHandle: Int = -1
    protected var resolutionHandle: Int = -1

    protected var inputWidth: Int = 1280
    protected var inputHeight: Int = 720

    private val vertexBuffer: FloatBuffer = createFloatBuffer(
        floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f,
        )
    )

    private val texCoordBuffer: FloatBuffer = createFloatBuffer(
        floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f,
        )
    )

    init {
        try {
            programId = createProgram(VERTEX_SHADER, fragmentShaderSource)
            positionHandle = GLES20.glGetAttribLocation(programId, "aPosition")
            texCoordHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")
            samplerHandle = GLES20.glGetUniformLocation(programId, "uTexSampler")
            texelSizeHandle = GLES20.glGetUniformLocation(programId, "uTexelSize")
            resolutionHandle = GLES20.glGetUniformLocation(programId, "uResolution")
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        } catch (e: RuntimeException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        this.inputWidth = inputWidth.coerceAtLeast(1)
        this.inputHeight = inputHeight.coerceAtLeast(1)
        return Size(this.inputWidth, this.inputHeight)
    }

    protected abstract fun bindExtraUniforms()

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            GLES20.glUseProgram(programId)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, inputTexId)
            GLES20.glUniform1i(samplerHandle, 0)

            GLES20.glUniform2f(
                texelSizeHandle,
                1.0f / inputWidth.toFloat(),
                1.0f / inputHeight.toFloat(),
            )
            GLES20.glUniform2f(resolutionHandle, inputWidth.toFloat(), inputHeight.toFloat())
            bindExtraUniforms()

            vertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(positionHandle)
            GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

            texCoordBuffer.position(0)
            GLES20.glEnableVertexAttribArray(texCoordHandle)
            GLES20.glVertexAttribPointer(texCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

            GLES20.glDisableVertexAttribArray(positionHandle)
            GLES20.glDisableVertexAttribArray(texCoordHandle)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun release() {
        super.release()
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
            programId = 0
        }
    }

    private fun createFloatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES20.glCreateProgram()
        if (program == 0) {
            throw RuntimeException("Failed to create OpenGL ES program")
        }
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] != GLES20.GL_TRUE) {
            val info = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            throw RuntimeException("Could not link GL program: $info")
        }
        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) {
            throw RuntimeException("Failed to create shader of type $type")
        }
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] != GLES20.GL_TRUE) {
            val info = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Could not compile shader: $info")
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTexCoord;
            }
        """
    }
}

/**
 * Pass 1: Resolution-adaptive 3x3-per-quadrant Generalized Kuwahara Painterly Abstraction.
 * Flattens photographic textures, skin pores, and camera grain into smooth flat paint regions
 * while preserving crisp object boundaries for Pass 2.
 */
@UnstableApi
class AnimeAbstractionShaderProgram(
    useHdr: Boolean,
    private val config: AnimeFilterConfig,
) : BaseQuadAnimeShaderProgram(useHdr, ABSTRACTION_FRAGMENT_SHADER) {

    private val celSmoothnessHandle: Int = GLES20.glGetUniformLocation(programId, "uCelSmoothness")
    private val animeIntensityHandle: Int = GLES20.glGetUniformLocation(programId, "uAnimeIntensity")

    override fun bindExtraUniforms() {
        GLES20.glUniform1f(celSmoothnessHandle, config.celSmoothness.coerceIn(0f, 1f))
        GLES20.glUniform1f(animeIntensityHandle, config.animeIntensity.coerceIn(0f, 1f))
    }

    companion object {
        private const val ABSTRACTION_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform vec2 uResolution;
            uniform float uCelSmoothness;
            uniform float uAnimeIntensity;
            varying vec2 vTexCoord;

            void main() {
                // Scale kernel proportionally to video resolution so 1080p/4K looks just as painterly as 480p
                float minDim = min(uResolution.x, uResolution.y);
                float resScale = clamp(minDim / 420.0, 1.0, 3.6);
                float radius = mix(0.85, 2.05, uCelSmoothness) * mix(0.55, 1.15, uAnimeIntensity);
                vec2 stepUv = uTexelSize * resScale * radius;

                vec3 m0 = vec3(0.0); vec3 s0 = vec3(0.0);
                vec3 m1 = vec3(0.0); vec3 s1 = vec3(0.0);
                vec3 m2 = vec3(0.0); vec3 s2 = vec3(0.0);
                vec3 m3 = vec3(0.0); vec3 s3 = vec3(0.0);

                // Quadrant 0: top-left (3x3 = 9 samples)
                for (int j = 0; j <= 2; j++) {
                    for (int i = 0; i <= 2; i++) {
                        vec3 c = texture2D(uTexSampler, clamp(vTexCoord + vec2(-float(i), -float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m0 += c; s0 += c * c;
                    }
                }
                // Quadrant 1: top-right
                for (int j = 0; j <= 2; j++) {
                    for (int i = 0; i <= 2; i++) {
                        vec3 c = texture2D(uTexSampler, clamp(vTexCoord + vec2(float(i), -float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m1 += c; s1 += c * c;
                    }
                }
                // Quadrant 2: bottom-left
                for (int j = 0; j <= 2; j++) {
                    for (int i = 0; i <= 2; i++) {
                        vec3 c = texture2D(uTexSampler, clamp(vTexCoord + vec2(-float(i), float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m2 += c; s2 += c * c;
                    }
                }
                // Quadrant 3: bottom-right
                for (int j = 0; j <= 2; j++) {
                    for (int i = 0; i <= 2; i++) {
                        vec3 c = texture2D(uTexSampler, clamp(vTexCoord + vec2(float(i), float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m3 += c; s3 += c * c;
                    }
                }

                float n = 9.0;
                m0 /= n; s0 = abs(s0 / n - m0 * m0);
                m1 /= n; s1 = abs(s1 / n - m1 * m1);
                m2 /= n; s2 = abs(s2 / n - m2 * m2);
                m3 /= n; s3 = abs(s3 / n - m3 * m3);

                float v0 = s0.r + s0.g + s0.b;
                float v1 = s1.r + s1.g + s1.b;
                float v2 = s2.r + s2.g + s2.b;
                float v3 = s3.r + s3.g + s3.b;

                // Generalized Kuwahara weighting eliminates harsh square blocks while flattening textures
                float sharpness = 18.0;
                float w0 = 1.0 / (0.0004 + v0 * v0 * sharpness);
                float w1 = 1.0 / (0.0004 + v1 * v1 * sharpness);
                float w2 = 1.0 / (0.0004 + v2 * v2 * sharpness);
                float w3 = 1.0 / (0.0004 + v3 * v3 * sharpness);
                float wSum = w0 + w1 + w2 + w3;

                vec3 kuwahara = (m0 * w0 + m1 * w1 + m2 * w2 + m3 * w3) / wSum;
                vec4 original = texture2D(uTexSampler, vTexCoord);
                vec3 outColor = mix(original.rgb, kuwahara, mix(0.40, 1.0, uAnimeIntensity));
                gl_FragColor = vec4(clamp(outColor, 0.0, 1.0), original.a);
            }
        """
    }
}

/**
 * Pass 2: Second-stage cel tightening, HSV anime color palette boost, hard-edged cel shadow cuts
 * with cool/warm shadow tinting, highlight bloom, and bold multi-scale Sobel + XDoG ink lines.
 */
@UnstableApi
class AnimeCelInkShaderProgram(
    useHdr: Boolean,
    private val config: AnimeFilterConfig,
) : BaseQuadAnimeShaderProgram(useHdr, CEL_INK_FRAGMENT_SHADER) {

    private val inkStrengthHandle: Int = GLES20.glGetUniformLocation(programId, "uInkStrength")
    private val celSmoothnessHandle: Int = GLES20.glGetUniformLocation(programId, "uCelSmoothness")
    private val vibranceHandle: Int = GLES20.glGetUniformLocation(programId, "uVibrance")
    private val styleModeHandle: Int = GLES20.glGetUniformLocation(programId, "uStyleMode")
    private val celBandsHandle: Int = GLES20.glGetUniformLocation(programId, "uCelBands")
    private val animeIntensityHandle: Int = GLES20.glGetUniformLocation(programId, "uAnimeIntensity")

    override fun bindExtraUniforms() {
        GLES20.glUniform1f(inkStrengthHandle, config.inkStrength.coerceIn(0f, 1f))
        GLES20.glUniform1f(celSmoothnessHandle, config.celSmoothness.coerceIn(0f, 1f))
        GLES20.glUniform1f(vibranceHandle, config.colorVibrance.coerceIn(0f, 1f))
        GLES20.glUniform1f(styleModeHandle, config.preset.modeIndex)
        GLES20.glUniform1f(celBandsHandle, config.preset.celBands)
        GLES20.glUniform1f(animeIntensityHandle, config.animeIntensity.coerceIn(0f, 1f))
    }

    companion object {
        private const val CEL_INK_FRAGMENT_SHADER = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif

            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform vec2 uResolution;
            uniform float uInkStrength;
            uniform float uCelSmoothness;
            uniform float uVibrance;
            uniform float uStyleMode;
            uniform float uCelBands;
            uniform float uAnimeIntensity;
            varying vec2 vTexCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            vec3 rgb2hsv(vec3 c) {
                vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
                vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
                vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
                float d = q.x - min(q.w, q.y);
                float e = 1.0e-5;
                return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
            }

            vec3 hsv2rgb(vec3 c) {
                vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
                vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
                return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
            }

            // Second-stage 2x2 Kuwahara tightens regions into crisp flat cel paint
            vec3 tightenCel(vec2 uv, vec2 stepUv) {
                vec3 m0 = vec3(0.0); vec3 s0 = vec3(0.0);
                vec3 m1 = vec3(0.0); vec3 s1 = vec3(0.0);
                vec3 m2 = vec3(0.0); vec3 s2 = vec3(0.0);
                vec3 m3 = vec3(0.0); vec3 s3 = vec3(0.0);

                for (int j = 0; j <= 1; j++) {
                    for (int i = 0; i <= 1; i++) {
                        vec3 c0 = texture2D(uTexSampler, clamp(uv + vec2(-float(i), -float(j)) * stepUv, 0.0, 1.0)).rgb;
                        vec3 c1 = texture2D(uTexSampler, clamp(uv + vec2(float(i), -float(j)) * stepUv, 0.0, 1.0)).rgb;
                        vec3 c2 = texture2D(uTexSampler, clamp(uv + vec2(-float(i), float(j)) * stepUv, 0.0, 1.0)).rgb;
                        vec3 c3 = texture2D(uTexSampler, clamp(uv + vec2(float(i), float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m0 += c0; s0 += c0 * c0;
                        m1 += c1; s1 += c1 * c1;
                        m2 += c2; s2 += c2 * c2;
                        m3 += c3; s3 += c3 * c3;
                    }
                }
                m0 *= 0.25; s0 = abs(s0 * 0.25 - m0 * m0);
                m1 *= 0.25; s1 = abs(s1 * 0.25 - m1 * m1);
                m2 *= 0.25; s2 = abs(s2 * 0.25 - m2 * m2);
                m3 *= 0.25; s3 = abs(s3 * 0.25 - m3 * m3);

                float v0 = s0.r + s0.g + s0.b;
                float v1 = s1.r + s1.g + s1.b;
                float v2 = s2.r + s2.g + s2.b;
                float v3 = s3.r + s3.g + s3.b;

                vec3 best = m0;
                float minV = v0;
                if (v1 < minV) { minV = v1; best = m1; }
                if (v2 < minV) { minV = v2; best = m2; }
                if (v3 < minV) { best = m3; }
                return best;
            }

            // Sharp anime cel band quantization (tight shadow cuts with minimal anti-aliased transition)
            float crispCelStep(float val, float bands) {
                float scaled = clamp(val, 0.0, 0.999) * bands;
                float idx = floor(scaled);
                float frac = fract(scaled);
                float cut = smoothstep(0.42, 0.58, frac);
                float stepped = (idx + cut) / bands;
                return clamp(stepped * 0.88 + 0.10, 0.06, 1.0);
            }

            float sampleSobel(vec2 uv, vec2 stepUv) {
                float tl = luma(texture2D(uTexSampler, clamp(uv + vec2(-stepUv.x, -stepUv.y), 0.0, 1.0)).rgb);
                float tc = luma(texture2D(uTexSampler, clamp(uv + vec2(0.0, -stepUv.y), 0.0, 1.0)).rgb);
                float tr = luma(texture2D(uTexSampler, clamp(uv + vec2(stepUv.x, -stepUv.y), 0.0, 1.0)).rgb);
                float ml = luma(texture2D(uTexSampler, clamp(uv + vec2(-stepUv.x, 0.0), 0.0, 1.0)).rgb);
                float mr = luma(texture2D(uTexSampler, clamp(uv + vec2(stepUv.x, 0.0), 0.0, 1.0)).rgb);
                float bl = luma(texture2D(uTexSampler, clamp(uv + vec2(-stepUv.x, stepUv.y), 0.0, 1.0)).rgb);
                float bc = luma(texture2D(uTexSampler, clamp(uv + vec2(0.0, stepUv.y), 0.0, 1.0)).rgb);
                float br = luma(texture2D(uTexSampler, clamp(uv + vec2(stepUv.x, stepUv.y), 0.0, 1.0)).rgb);

                float gx = -tl - 2.0 * ml - bl + tr + 2.0 * mr + br;
                float gy = -tl - 2.0 * tc - tr + bl + 2.0 * bc + br;
                return sqrt(gx * gx + gy * gy);
            }

            void main() {
                float minDim = min(uResolution.x, uResolution.y);
                float resScale = clamp(minDim / 420.0, 1.0, 3.6);

                vec4 baseSample = texture2D(uTexSampler, vTexCoord);
                vec3 flatPaint = tightenCel(vTexCoord, uTexelSize * resScale * mix(0.65, 1.25, uCelSmoothness));
                flatPaint = mix(baseSample.rgb, flatPaint, mix(0.45, 1.0, uAnimeIntensity));

                // HSV Anime Color Palette Transformation (vivid anime saturation + crisp value bands)
                vec3 hsv = rgb2hsv(flatPaint);
                // Boost saturation cleanly so muted video colors look illustrated
                float satBoost = mix(1.0, 1.65, uVibrance) * mix(0.85, 1.15, uAnimeIntensity);
                hsv.y = clamp(pow(hsv.y, 0.76) * satBoost, 0.0, 0.96);

                // Quantize hue slightly into cleaner color regions while keeping skin tones natural
                float hueSteps = 28.0;
                hsv.x = mix(hsv.x, floor(hsv.x * hueSteps + 0.5) / hueSteps, 0.25 * uAnimeIntensity);

                // Quantize Value (brightness) into distinct anime cel tiers
                float rawV = hsv.z;
                float celV = crispCelStep(rawV, uCelBands);
                hsv.z = mix(rawV, celV, mix(0.45, 0.93, uAnimeIntensity));
                vec3 celRgb = hsv2rgb(hsv);

                // Soft anime specular bloom from bright neighbors
                vec2 bloomOff = uTexelSize * resScale * 2.2;
                vec3 bSum =
                    texture2D(uTexSampler, clamp(vTexCoord + vec2(-bloomOff.x, -bloomOff.y), 0.0, 1.0)).rgb +
                    texture2D(uTexSampler, clamp(vTexCoord + vec2(bloomOff.x, -bloomOff.y), 0.0, 1.0)).rgb +
                    texture2D(uTexSampler, clamp(vTexCoord + vec2(-bloomOff.x, bloomOff.y), 0.0, 1.0)).rgb +
                    texture2D(uTexSampler, clamp(vTexCoord + vec2(bloomOff.x, bloomOff.y), 0.0, 1.0)).rgb;
                vec3 bloom = max(bSum * 0.25 - vec3(0.66), vec3(0.0)) * 0.65 * uAnimeIntensity;

                // Style-specific Anime Color & Shadow Grading
                vec3 inkColor = vec3(0.04, 0.03, 0.07);
                float shadowMask = 1.0 - smoothstep(0.18, 0.50, celV);
                float hiMask = smoothstep(0.72, 0.96, celV);

                if (uStyleMode < 0.5) {
                    // Shonen Cel: cool indigo-violet anime shadow tint + crisp sunny highlights
                    celRgb = mix(celRgb, celRgb * vec3(0.78, 0.75, 1.18), shadowMask * 0.60 * uAnimeIntensity);
                    celRgb = mix(celRgb, celRgb + vec3(0.08, 0.06, 0.03), hiMask * 0.55);
                    celRgb += bloom * vec3(1.0, 0.95, 0.90);
                } else if (uStyleMode < 1.5) {
                    // Pastel Dream (Ghibli): warm sunlit air, lifted pastel shadows, sepia ink
                    celRgb = mix(celRgb, vec3(0.98, 0.93, 0.84), 0.16 * uAnimeIntensity);
                    celRgb = mix(celRgb, celRgb * vec3(0.86, 0.82, 1.08), shadowMask * 0.42);
                    celRgb += bloom * vec3(1.10, 0.98, 0.80);
                    inkColor = vec3(0.19, 0.11, 0.12);
                } else if (uStyleMode < 2.5) {
                    // Neo-Tokyo Cyber: deep purple shadows, neon magenta/cyan highlights
                    celRgb = mix(celRgb, celRgb * vec3(0.65, 0.60, 1.32), shadowMask * 0.72);
                    celRgb = mix(celRgb, celRgb + vec3(0.16, 0.04, 0.18), hiMask * 0.55);
                    celRgb += bloom * vec3(0.35, 0.95, 1.15);
                    inkColor = vec3(0.03, 0.02, 0.11);
                } else {
                    // Manga Ink: stark paper & black ink + 45-degree halftone screentone dots
                    float monoLum = luma(celRgb);
                    float bands = crispCelStep(monoLum, 3.0);
                    vec2 dotCoord = (gl_FragCoord.xy / resScale) * 0.65;
                    float rotX = dotCoord.x * 0.7071 - dotCoord.y * 0.7071;
                    float rotY = dotCoord.x * 0.7071 + dotCoord.y * 0.7071;
                    float halftone = sin(rotX * 3.14159) * sin(rotY * 3.14159);
                    float tone = smoothstep(0.24, 0.78, bands + halftone * 0.18);
                    celRgb = mix(vec3(0.07, 0.06, 0.09), vec3(0.96, 0.94, 0.89), tone);
                    inkColor = vec3(0.02, 0.02, 0.03);
                }

                // Multi-scale Sobel + Difference-of-Luminance ink contours on smoothed Pass 1 frame
                vec2 fineStep = uTexelSize * resScale * mix(0.65, 1.25, uInkStrength);
                vec2 boldStep = fineStep * 1.85;
                float gFine = sampleSobel(vTexCoord, fineStep);
                float gBold = sampleSobel(vTexCoord, boldStep);

                // Local contrast dip (XDoG-style dark valley detection for anime facial/hair lines)
                float cLuma = luma(baseSample.rgb);
                float avgLuma = 0.25 * (
                    luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(-boldStep.x, 0.0), 0.0, 1.0)).rgb) +
                    luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(boldStep.x, 0.0), 0.0, 1.0)).rgb) +
                    luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(0.0, -boldStep.y), 0.0, 1.0)).rgb) +
                    luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(0.0, boldStep.y), 0.0, 1.0)).rgb)
                );
                float valleyEdge = max(0.0, avgLuma - cLuma) * 2.6;

                float edgeSignal = max(max(gFine, gBold * 0.88), valleyEdge);
                float lowT = mix(0.32, 0.085, uInkStrength);
                float highT = lowT + 0.11;
                float inkMask = smoothstep(lowT, highT, edgeSignal) * smoothstep(0.0, 0.10, uInkStrength);

                // Neo-Tokyo neon cyan rim highlight next to dark ink lines
                if (uStyleMode > 1.5 && uStyleMode < 2.5) {
                    float rimMask = smoothstep(lowT * 0.68, lowT, edgeSignal) * (1.0 - inkMask);
                    celRgb = mix(celRgb, vec3(0.0, 0.92, 1.0), rimMask * 0.48 * uInkStrength);
                }

                vec3 finalRgb = mix(celRgb, inkColor, inkMask * 0.96);
                gl_FragColor = vec4(clamp(finalRgb, 0.0, 1.0), baseSample.a);
            }
        """
    }
}

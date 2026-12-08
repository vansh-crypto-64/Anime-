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

/**
 * Hardware-accelerated OpenGL ES 2.0 ShaderProgram that converts live video frames into
 * Anime / Cel-Shaded style via a 3-stage pipeline:
 * 1) 4-quadrant Kuwahara edge-preserving painterly smoothing
 * 2) Vibrance & smoothstep cel-band quantization + preset color grading / manga halftone
 * 3) 3x3 Sobel luminance ink linework compositing
 */
@UnstableApi
class AnimeShaderProgram(
    useHdr: Boolean,
    private val config: AnimeFilterConfig,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private var programId: Int = 0
    private var positionHandle: Int = -1
    private var texCoordHandle: Int = -1
    private var samplerHandle: Int = -1
    private var texelSizeHandle: Int = -1
    private var resolutionHandle: Int = -1
    private var inkStrengthHandle: Int = -1
    private var celSmoothnessHandle: Int = -1
    private var vibranceHandle: Int = -1
    private var styleModeHandle: Int = -1
    private var celBandsHandle: Int = -1

    private var inputWidth: Int = 1280
    private var inputHeight: Int = 720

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
            programId = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            positionHandle = GLES20.glGetAttribLocation(programId, "aPosition")
            texCoordHandle = GLES20.glGetAttribLocation(programId, "aTexCoord")
            samplerHandle = GLES20.glGetUniformLocation(programId, "uTexSampler")
            texelSizeHandle = GLES20.glGetUniformLocation(programId, "uTexelSize")
            resolutionHandle = GLES20.glGetUniformLocation(programId, "uResolution")
            inkStrengthHandle = GLES20.glGetUniformLocation(programId, "uInkStrength")
            celSmoothnessHandle = GLES20.glGetUniformLocation(programId, "uCelSmoothness")
            vibranceHandle = GLES20.glGetUniformLocation(programId, "uVibrance")
            styleModeHandle = GLES20.glGetUniformLocation(programId, "uStyleMode")
            celBandsHandle = GLES20.glGetUniformLocation(programId, "uCelBands")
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

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            GLES20.glUseProgram(programId)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, inputTexId)
            GLES20.glUniform1i(samplerHandle, 0)

            GLES20.glUniform2f(texelSizeHandle, 1.0f / inputWidth.toFloat(), 1.0f / inputHeight.toFloat())
            GLES20.glUniform2f(resolutionHandle, inputWidth.toFloat(), inputHeight.toFloat())
            GLES20.glUniform1f(inkStrengthHandle, config.inkStrength.coerceIn(0f, 1f))
            GLES20.glUniform1f(celSmoothnessHandle, config.celSmoothness.coerceIn(0f, 1f))
            GLES20.glUniform1f(vibranceHandle, config.colorVibrance.coerceIn(0f, 1f))
            GLES20.glUniform1f(styleModeHandle, config.preset.modeIndex)
            GLES20.glUniform1f(celBandsHandle, config.preset.celBands)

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

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform vec2 uResolution;
            uniform float uInkStrength;
            uniform float uCelSmoothness;
            uniform float uVibrance;
            uniform float uStyleMode;
            uniform float uCelBands;
            varying vec2 vTexCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.299, 0.587, 0.114));
            }

            // 4-quadrant Kuwahara filter (2x2 samples per quadrant) for flat cel paint regions
            vec3 kuwaharaFilter(vec2 uv, float radiusScale) {
                vec2 stepUv = uTexelSize * radiusScale;

                vec3 m0 = vec3(0.0); vec3 s0 = vec3(0.0);
                vec3 m1 = vec3(0.0); vec3 s1 = vec3(0.0);
                vec3 m2 = vec3(0.0); vec3 s2 = vec3(0.0);
                vec3 m3 = vec3(0.0); vec3 s3 = vec3(0.0);

                // Quadrant 0: top-left (-x, -y)
                for (int j = 0; j <= 1; j++) {
                    for (int i = 0; i <= 1; i++) {
                        vec3 c = texture2D(uTexSampler, clamp(uv + vec2(-float(i), -float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m0 += c;
                        s0 += c * c;
                    }
                }
                // Quadrant 1: top-right (+x, -y)
                for (int j = 0; j <= 1; j++) {
                    for (int i = 0; i <= 1; i++) {
                        vec3 c = texture2D(uTexSampler, clamp(uv + vec2(float(i), -float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m1 += c;
                        s1 += c * c;
                    }
                }
                // Quadrant 2: bottom-left (-x, +y)
                for (int j = 0; j <= 1; j++) {
                    for (int i = 0; i <= 1; i++) {
                        vec3 c = texture2D(uTexSampler, clamp(uv + vec2(-float(i), float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m2 += c;
                        s2 += c * c;
                    }
                }
                // Quadrant 3: bottom-right (+x, +y)
                for (int j = 0; j <= 1; j++) {
                    for (int i = 0; i <= 1; i++) {
                        vec3 c = texture2D(uTexSampler, clamp(uv + vec2(float(i), float(j)) * stepUv, 0.0, 1.0)).rgb;
                        m3 += c;
                        s3 += c * c;
                    }
                }

                float n = 4.0;
                m0 /= n; s0 = abs(s0 / n - m0 * m0);
                m1 /= n; s1 = abs(s1 / n - m1 * m1);
                m2 /= n; s2 = abs(s2 / n - m2 * m2);
                m3 /= n; s3 = abs(s3 / n - m3 * m3);

                float v0 = s0.r + s0.g + s0.b;
                float v1 = s1.r + s1.g + s1.b;
                float v2 = s2.r + s2.g + s2.b;
                float v3 = s3.r + s3.g + s3.b;

                vec3 bestMean = m0;
                float minVar = v0;
                if (v1 < minVar) { minVar = v1; bestMean = m1; }
                if (v2 < minVar) { minVar = v2; bestMean = m2; }
                if (v3 < minVar) { bestMean = m3; }
                return bestMean;
            }

            // Smooth cel-band tone quantization to prevent harsh aliasing
            float softCelQuantize(float val, float bands) {
                float scaled = clamp(val, 0.0, 0.999) * bands;
                float idx = floor(scaled);
                float frac = fract(scaled);
                float smoothFrac = smoothstep(0.32, 0.68, frac);
                return clamp((idx + smoothFrac * 0.35 + 0.25) / bands, 0.04, 1.0);
            }

            void main() {
                vec4 original = texture2D(uTexSampler, vTexCoord);
                float kRadius = mix(0.85, 2.5, uCelSmoothness);
                vec3 smoothColor = kuwaharaFilter(vTexCoord, kRadius);

                // Blend slight original detail back when cel smoothness is lower
                vec3 baseColor = mix(original.rgb, smoothColor, mix(0.45, 0.98, uCelSmoothness));

                // Vibrance boost (protects already saturated colors from clipping)
                float lum = luma(baseColor);
                float maxC = max(baseColor.r, max(baseColor.g, baseColor.b));
                float minC = min(baseColor.r, min(baseColor.g, baseColor.b));
                float sat = maxC - minC;
                float vibranceGain = 1.0 + uVibrance * 0.95 * (1.0 - sat * 0.55);
                vec3 vivid = clamp(mix(vec3(lum), baseColor, vibranceGain), 0.0, 1.0);

                // Cel-shaded luminance quantization
                float vividLum = max(luma(vivid), 0.001);
                float targetLum = softCelQuantize(vividLum, uCelBands);
                vec3 celColor = clamp(vivid * (targetLum / vividLum), 0.0, 1.0);
                // Blend softly toward vivid so midtone hues stay rich
                celColor = mix(vivid, celColor, 0.62);

                // Style-specific Anime Color Grading
                vec3 inkColor = vec3(0.06, 0.04, 0.09);
                if (uStyleMode < 0.5) {
                    // Shonen Cel: crisp daylight contrast & warm-cool balance
                    celColor = pow(celColor, vec3(0.95));
                    celColor = mix(celColor, celColor * vec3(1.04, 1.01, 1.02), 0.5);
                } else if (uStyleMode < 1.5) {
                    // Pastel Dream (Ghibli): lifted shadows, warm sunlit glow, sepia ink
                    celColor = mix(celColor, vec3(0.98, 0.94, 0.88), 0.14);
                    celColor *= vec3(1.04, 1.01, 0.93);
                    inkColor = vec3(0.21, 0.13, 0.14);
                } else if (uStyleMode < 2.5) {
                    // Neo-Tokyo Cyber: deep indigo shadows + cyan/magenta rim split
                    float shadowMask = 1.0 - smoothstep(0.15, 0.55, targetLum);
                    float hiMask = smoothstep(0.58, 0.95, targetLum);
                    celColor = mix(celColor, celColor * vec3(0.76, 0.72, 1.25), shadowMask * 0.55);
                    celColor = mix(celColor, celColor + vec3(0.12, 0.03, 0.14), hiMask * 0.45);
                    inkColor = vec3(0.05, 0.03, 0.14);
                } else {
                    // Manga Ink: crisp B&W paper + procedural 45-deg halftone dots in midtones
                    float monoLum = luma(celColor);
                    float bands = softCelQuantize(monoLum, 4.0);
                    vec2 dotCoord = gl_FragCoord.xy * 0.45;
                    float rotX = dotCoord.x * 0.7071 - dotCoord.y * 0.7071;
                    float rotY = dotCoord.x * 0.7071 + dotCoord.y * 0.7071;
                    float halftone = sin(rotX * 3.14159) * sin(rotY * 3.14159);
                    float tone = smoothstep(0.18, 0.86, bands + halftone * 0.13);
                    celColor = mix(vec3(0.10, 0.09, 0.12), vec3(0.96, 0.94, 0.89), tone);
                    inkColor = vec3(0.04, 0.03, 0.05);
                }

                // 3x3 Sobel luminance edge detection for crisp anime ink lines
                vec2 edgeStep = uTexelSize * mix(0.85, 1.45, uInkStrength);
                float tl = luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(-edgeStep.x, -edgeStep.y), 0.0, 1.0)).rgb);
                float tc = luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(0.0, -edgeStep.y), 0.0, 1.0)).rgb);
                float tr = luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(edgeStep.x, -edgeStep.y), 0.0, 1.0)).rgb);
                float ml = luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(-edgeStep.x, 0.0), 0.0, 1.0)).rgb);
                float mr = luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(edgeStep.x, 0.0), 0.0, 1.0)).rgb);
                float bl = luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(-edgeStep.x, edgeStep.y), 0.0, 1.0)).rgb);
                float bc = luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(0.0, edgeStep.y), 0.0, 1.0)).rgb);
                float br = luma(texture2D(uTexSampler, clamp(vTexCoord + vec2(edgeStep.x, edgeStep.y), 0.0, 1.0)).rgb);

                float gx = -tl - 2.0 * ml - bl + tr + 2.0 * mr + br;
                float gy = -tl - 2.0 * tc - tr + bl + 2.0 * bc + br;
                float grad = sqrt(gx * gx + gy * gy);

                float lowT = mix(0.42, 0.13, uInkStrength);
                float highT = lowT + 0.18;
                float inkMask = smoothstep(lowT, highT, grad) * smoothstep(0.0, 0.12, uInkStrength);

                // In Neo-Tokyo mode, add subtle cyan neon rim accent just beside strong edges
                if (uStyleMode > 1.5 && uStyleMode < 2.5) {
                    float rimMask = smoothstep(lowT * 0.75, lowT, grad) * (1.0 - inkMask);
                    celColor = mix(celColor, vec3(0.0, 0.90, 1.0), rimMask * 0.32 * uInkStrength);
                }

                vec3 finalRgb = mix(celColor, inkColor, inkMask * 0.92);
                gl_FragColor = vec4(clamp(finalRgb, 0.0, 1.0), original.a);
            }
        """
    }
}

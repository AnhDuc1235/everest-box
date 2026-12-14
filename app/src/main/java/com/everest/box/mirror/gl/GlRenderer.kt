package com.everest.box.mirror.gl

import android.graphics.Bitmap
import android.graphics.RectF
import android.opengl.GLES11Ext
import android.opengl.GLES20.*
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Draws onto the car surface:
 *  - an Everest-blue gradient background,
 *  - the phone frame (external OES texture straight from the VirtualDisplay, zero copy)
 *    clipped to a rounded rectangle with an anti-aliased SDF mask,
 *  - or a pre-rendered idle card while no frames are available.
 */
class GlRenderer {
    private val quad: FloatBuffer = floatBuffer(8)
    private val texCoords: FloatBuffer = floatBuffer(8).apply {
        put(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)); position(0)
    }
    private val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val flipY = FloatArray(16).also {
        Matrix.setIdentityM(it, 0); Matrix.translateM(it, 0, 0f, 1f, 0f); Matrix.scaleM(it, 0, 1f, -1f, 1f)
    }

    private val bg = Program(VERTEX, FRAG_BACKGROUND)
    private val oes = Program(VERTEX, FRAG_OES)
    private val tex2d = Program(VERTEX, FRAG_TEX)
    private var idleTexture = 0

    fun createOesTexture(): Int {
        val ids = IntArray(1)
        glGenTextures(1, ids, 0)
        glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, ids[0])
        glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    fun deleteTexture(id: Int) {
        if (id != 0) glDeleteTextures(1, intArrayOf(id), 0)
    }

    fun setIdleBitmap(bitmap: Bitmap) {
        deleteTexture(idleTexture)
        val ids = IntArray(1)
        glGenTextures(1, ids, 0)
        idleTexture = ids[0]
        glBindTexture(GL_TEXTURE_2D, idleTexture)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, bitmap, 0)
    }

    fun drawIdle(width: Int, height: Int) {
        glViewport(0, 0, width, height)
        glDisable(GL_BLEND)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, idleTexture)
        glUseProgram(tex2d.id)
        glUniform1i(tex2d.uniform("uTex"), 0)
        drawQuad(tex2d, 0f, 0f, width.toFloat(), height.toFloat(), width, height, flipY)
    }

    fun drawMirror(texture: Int, texMatrix: FloatArray, rect: RectF, radius: Float, width: Int, height: Int) {
        glViewport(0, 0, width, height)
        glDisable(GL_BLEND)
        glUseProgram(bg.id)
        glUniform2f(bg.uniform("uSize"), width.toFloat(), height.toFloat())
        drawQuad(bg, 0f, 0f, width.toFloat(), height.toFloat(), width, height, identity)

        glEnable(GL_BLEND)
        // Blend colour, but keep destination alpha opaque (the car side encodes to video).
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ZERO, GL_ONE)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture)
        glUseProgram(oes.id)
        glUniform1i(oes.uniform("uTex"), 0)
        // gl_FragCoord has a bottom-left origin.
        glUniform4f(oes.uniform("uRect"), rect.left, height - rect.bottom, rect.right, height - rect.top)
        glUniform1f(oes.uniform("uRadius"), radius)
        drawQuad(oes, rect.left, rect.top, rect.right, rect.bottom, width, height, texMatrix)
        glDisable(GL_BLEND)
    }

    /** Rect given in surface pixels with a top-left origin. */
    private fun drawQuad(
        p: Program, l: Float, t: Float, r: Float, b: Float, w: Int, h: Int, texMatrix: FloatArray,
    ) {
        val x0 = l / w * 2f - 1f
        val x1 = r / w * 2f - 1f
        val y0 = 1f - b / h * 2f
        val y1 = 1f - t / h * 2f
        quad.clear()
        quad.put(x0).put(y0).put(x1).put(y0).put(x0).put(y1).put(x1).put(y1)
        quad.position(0)

        glUseProgram(p.id)
        glUniformMatrix4fv(p.uTexMatrix, 1, false, texMatrix, 0)
        glEnableVertexAttribArray(p.aPos)
        glVertexAttribPointer(p.aPos, 2, GL_FLOAT, false, 0, quad)
        if (p.aTex >= 0) {
            texCoords.position(0)
            glEnableVertexAttribArray(p.aTex)
            glVertexAttribPointer(p.aTex, 2, GL_FLOAT, false, 0, texCoords)
        }
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        glDisableVertexAttribArray(p.aPos)
        if (p.aTex >= 0) glDisableVertexAttribArray(p.aTex)
    }

    private class Program(vertex: String, fragment: String) {
        val id: Int = link(compile(GL_VERTEX_SHADER, vertex), compile(GL_FRAGMENT_SHADER, fragment))
        val aPos = glGetAttribLocation(id, "aPos")
        val aTex = glGetAttribLocation(id, "aTex")
        val uTexMatrix = glGetUniformLocation(id, "uTexMatrix")
        private val cache = HashMap<String, Int>()
        fun uniform(name: String) = cache.getOrPut(name) { glGetUniformLocation(id, name) }

        private fun compile(type: Int, src: String): Int {
            val s = glCreateShader(type)
            glShaderSource(s, src)
            glCompileShader(s)
            val ok = IntArray(1)
            glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
            check(ok[0] == GL_TRUE) { "Shader error: " + glGetShaderInfoLog(s) }
            return s
        }

        private fun link(vs: Int, fs: Int): Int {
            val prog = glCreateProgram()
            glAttachShader(prog, vs)
            glAttachShader(prog, fs)
            glLinkProgram(prog)
            val ok = IntArray(1)
            glGetProgramiv(prog, GL_LINK_STATUS, ok, 0)
            check(ok[0] == GL_TRUE) { "Link error: " + glGetProgramInfoLog(prog) }
            glDeleteShader(vs)
            glDeleteShader(fs)
            return prog
        }
    }

    private companion object {
        fun floatBuffer(count: Int): FloatBuffer =
            ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

        const val VERTEX = """
            attribute vec4 aPos;
            attribute vec4 aTex;
            uniform mat4 uTexMatrix;
            varying vec2 vTex;
            void main() {
                gl_Position = aPos;
                vTex = (uTexMatrix * aTex).xy;
            }
        """

        const val FRAG_BACKGROUND = """
            precision mediump float;
            uniform vec2 uSize;
            void main() {
                vec2 uv = gl_FragCoord.xy / uSize;
                vec3 top = vec3(0.039, 0.165, 0.369);
                vec3 bottom = vec3(0.008, 0.043, 0.110);
                vec3 col = mix(bottom, top, uv.y);
                float glow = smoothstep(0.85, 0.0, distance(uv, vec2(0.12, 1.0)));
                col += vec3(0.24, 0.55, 1.0) * glow * 0.22;
                gl_FragColor = vec4(col, 1.0);
            }
        """

        const val FRAG_OES = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTex;
            uniform samplerExternalOES uTex;
            uniform vec4 uRect;
            uniform float uRadius;
            void main() {
                vec2 c = (uRect.xy + uRect.zw) * 0.5;
                vec2 h = (uRect.zw - uRect.xy) * 0.5;
                vec2 q = abs(gl_FragCoord.xy - c) - (h - vec2(uRadius));
                float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - uRadius;
                float a = clamp(0.5 - d, 0.0, 1.0);
                gl_FragColor = vec4(texture2D(uTex, vTex).rgb, a);
            }
        """

        const val FRAG_TEX = """
            precision mediump float;
            varying vec2 vTex;
            uniform sampler2D uTex;
            void main() {
                gl_FragColor = vec4(texture2D(uTex, vTex).rgb, 1.0);
            }
        """
    }
}

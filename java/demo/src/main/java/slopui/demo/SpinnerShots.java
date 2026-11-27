package slopui.demo;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33.*;

/**
 * Pictures of the Spinner as the GL painter draws it: frames of a turn at several sizes side by side, as PNGs
 * (frame-NNN.png) in the folder given.
 *   java -cp slopui-demo.jar slopui.demo.SpinnerShots OUT [frames] [colour] [size,size,...]
 */
public final class SpinnerShots {
    private SpinnerShots() {
    }

    public static void main(String[] args) throws Exception {
        java.io.File out = new java.io.File(args[0]);
        out.mkdirs();
        int frames = args.length > 1 ? Integer.parseInt(args[1]) : 72;
        int colour = args.length > 2 ? (int) Long.parseLong(args[2], 16) : 0xFFC8C8B8;
        int[] sizes = args.length > 3 ? java.util.Arrays.stream(args[3].split(",")).mapToInt(Integer::parseInt).toArray()
                : new int[] {160, 40, 24, 20};
        int w = 20, h = 80;
        for (int s : sizes) {
            w += Math.max(s, 60) + 20;
            h = Math.max(h, s + 80);
        }
        if (!glfwInit()) {
            throw new IllegalStateException("no GLFW");
        }
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        long win = glfwCreateWindow(w, h, "shots", 0, 0);
        glfwMakeContextCurrent(win);
        org.lwjgl.opengl.GL.createCapabilities();
        int[] fb = new int[2];
        try (slopui.gl.GlPainter p = new slopui.gl.GlPainter()) {
            int[] wa = new int[1], ha = new int[1];
            glfwGetFramebufferSize(win, wa, ha);
            int fw = wa[0], fh = ha[0];
            java.nio.ByteBuffer px = org.lwjgl.BufferUtils.createByteBuffer(fw * fh * 4);
            for (int f = 0; f < frames; f++) {
                double time = slopui.Spinner.PERIOD * f / frames;
                glViewport(0, 0, fw, fh);
                glClearColor(0, 0, 0, 1);
                glClear(GL_COLOR_BUFFER_BIT);
                p.begin(fw, fh, 1);
                int x = 10;
                for (int s : sizes) {
                    slopui.Spinner.draw(p, x + s / 2f, h / 2f, s, colour, time, 1);
                    x += Math.max(s, 60) + 20;
                }
                p.end();
                glFinish();
                glReadPixels(0, 0, fw, fh, GL_RGBA, GL_UNSIGNED_BYTE, px);
                java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(fw, fh,
                        java.awt.image.BufferedImage.TYPE_INT_RGB);
                for (int yy = 0; yy < fh; yy++) {
                    for (int xx = 0; xx < fw; xx++) {
                        int i = ((fh - 1 - yy) * fw + xx) * 4;
                        im.setRGB(xx, yy, (px.get(i) & 0xFF) << 16 | (px.get(i + 1) & 0xFF) << 8 | px.get(i + 2) & 0xFF);
                    }
                }
                javax.imageio.ImageIO.write(im, "png", new java.io.File(out, String.format("frame-%03d.png", f)));
            }
        }
        glfwDestroyWindow(win);
        glfwTerminate();
    }
}

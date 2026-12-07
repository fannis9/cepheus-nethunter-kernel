package com.nhlocale.secondscreen;

import android.graphics.Bitmap;
import android.util.Log;
import java.io.DataInputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/** 极简 RFB(VNC) 客户端：只协商 Raw 编码，32bpp RGBA */
final class Rfb implements Runnable {
    interface CB {
        void onFrame(Bitmap bmp);
        void onStatus(String s);
        void onError(String s);
    }

    private final String host;
    private final int port;
    private final CB cb;
    private volatile boolean running = true;
    private Socket sock;
    private DataInputStream in;
    private OutputStream out;
    private int width, height;
    private Bitmap bmp;
    private int[] pixels;
    private boolean logged = false;
    private int bpp, depth, rmax, gmax, bmax, rshift, gshift, bshift, bytesPerPixel = 4;
    private boolean bigEndian, trueColor;

    Rfb(String host, int port, CB cb) { this.host = host; this.port = port; this.cb = cb; }

    void stop() {
        running = false;
        try { if (sock != null) sock.close(); } catch (Exception ignore) {}
    }

    private void send(byte[] b) throws Exception { out.write(b); out.flush(); }

    @Override public void run() {
        try {
            cb.onStatus("连接 " + host + ":" + port + " …");
            sock = new Socket();
            sock.connect(new InetSocketAddress(host, port), 5000);
            sock.setTcpNoDelay(true);
            in = new DataInputStream(sock.getInputStream());
            out = sock.getOutputStream();

            // 版本握手
            byte[] ver = new byte[12];
            in.readFully(ver);
            String sv = new String(ver).trim();
            if (!sv.startsWith("RFB 003.")) throw new Exception("不是 VNC 服务: " + sv);
            send("RFB 003.008\n".getBytes());

            // 安全类型
            int n = in.readUnsignedByte();
            if (n == 0) throw new Exception("服务器拒绝连接");
            int[] types = new int[n];
            boolean none = false;
            for (int i = 0; i < n; i++) { types[i] = in.readUnsignedByte(); if (types[i] == 1) none = true; }
            if (!none) throw new Exception("需要密码，暂不支持");
            send(new byte[]{1});
            int sec = in.readInt();
            if (sec != 0) throw new Exception("安全协商失败: " + sec);

            // ClientInit
            send(new byte[]{1});

            // ServerInit
            width = in.readUnsignedShort();
            height = in.readUnsignedShort();
            in.skipBytes(16);                       // 服务器像素格式（随后强制设置）
            int nameLen = in.readInt();
            if (nameLen > 0) in.skipBytes(nameLen);
            bytesPerPixel = 2;
            cb.onStatus("PF " + bpp + "/" + depth);
            cb.onStatus("PF bpp=" + bpp + " depth=" + depth + " be=" + bigEndian + " tc=" + trueColor
                    + " max=" + rmax + "/" + gmax + "/" + bmax
                    + " shift=" + rshift + "/" + gshift + "/" + bshift);

            cb.onStatus("分辨率 " + width + "x" + height);

            // SetPixelFormat: 16bpp RGB565（x11vnc 对该格式支持稳定）
            byte[] spf = new byte[20];
            spf[4] = 16;                 // bits-per-pixel
            spf[5] = 16;                 // depth
            spf[6] = 0;                  // little-endian
            spf[7] = 1;                  // true colour
            spf[8] = 0;  spf[9] = 31;    // red-max
            spf[10] = 0; spf[11] = 63;   // green-max
            spf[12] = 0; spf[13] = 31;   // blue-max
            spf[14] = 0; spf[15] = 11;   // red-shift
            spf[16] = 0; spf[17] = 5;    // green-shift
            spf[18] = 0; spf[19] = 0;    // blue-shift
            send(spf);

            // SetEncodings: 1 个编码 = Raw(0)
            // 格式：type(1) padding(1) count(2) encoding(4)
            send(new byte[]{2, 0, 0, 1, 0, 0, 0, 0});

            bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            pixels = new int[width * height];

            // 首次全量请求
            sendFbReq(0);

            byte[] hdr = new byte[4];
            while (running) {
                int type = in.readUnsignedByte();
                if (type == 0) {                       // FramebufferUpdate
                    in.skipBytes(1);
                    int rects = in.readUnsignedShort();
                    for (int r = 0; r < rects && running; r++) {
                        int x = in.readUnsignedShort(), y = in.readUnsignedShort();
                        int w = in.readUnsignedShort(), h = in.readUnsignedShort();
                        int enc = in.readInt();
                        if (enc != 0) {                // 非 Raw：跳过（我们只请求了 Raw）
                            throw new Exception("不支持的编码 " + enc);
                        }
                        byte[] data = new byte[w * h * bytesPerPixel];
                        in.readFully(data);
                        if (!logged) {
                            logged = true;
                            StringBuilder sb = new StringBuilder("rect " + x + "," + y + " " + w + "x" + h + " enc=" + enc + " :");
                            for (int k = 0; k < 32 && k < data.length; k++) sb.append(String.format("%02x", data[k]));
                            Log.i("RFB", sb.toString());
                        }
                        draw(x, y, w, h, data);
                    }
                    cb.onFrame(bmp);
                    sendFbReq(1);
                } else if (type == 1) {                // SetColourMapEntries
                    in.skipBytes(1 + 2);
                    int n2 = in.readUnsignedShort();
                    in.skipBytes(n2 * 6);
                } else if (type == 2) {                // Bell
                } else if (type == 3) {                // ServerCutText
                    in.skipBytes(3);
                    int len = in.readInt();
                    if (len > 0) in.skipBytes(len);
                } else {
                    throw new Exception("未知消息类型 " + type);
                }
            }
        } catch (Throwable t) {
            if (running) cb.onError(String.valueOf(t));
        }
    }

    private void sendFbReq(int incremental) throws Exception {
        byte[] b = new byte[10];
        b[0] = 3;
        b[1] = (byte) incremental;
        // x,y,w,h 全 0 表示整个画面
        b[6] = (byte) (width >> 8); b[7] = (byte) width;
        b[8] = (byte) (height >> 8); b[9] = (byte) height;
        send(b);
    }

    private void draw(int x, int y, int w, int h, byte[] d) {
        int bpp = bytesPerPixel;
        for (int row = 0; row < h; row++) {
            int base = row * w * bpp;
            int py = y + row;
            if (py >= height) break;
            for (int col = 0; col < w; col++) {
                int px = x + col;
                if (px >= width) continue;
                int i = base + col * bpp;
                int lo = d[i] & 0xFF, hi = d[i + 1] & 0xFF;
                int v = (lo << 8) | hi;                  // 大端 16 位
                int r = ((v >> 11) & 0x1F) * 255 / 31;
                int g = ((v >> 5) & 0x3F) * 255 / 63;
                int b = (v & 0x1F) * 255 / 31;
                pixels[py * width + px] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        bmp.setPixels(pixels, 0, width, 0, 0, width, height);
    }

    /** 发送鼠标事件；buttonMask: 1=左 2=中 4=右，8/16=滚轮 */
    void pointer(int buttonMask, int x, int y) {
        try {
            if (out == null) return;
            byte[] b = new byte[6];
            b[0] = 5;
            b[1] = (byte) buttonMask;
            b[2] = (byte) (x >> 8); b[3] = (byte) x;
            b[4] = (byte) (y >> 8); b[5] = (byte) y;
            out.write(b); out.flush();
        } catch (Exception ignore) {}
    }
}

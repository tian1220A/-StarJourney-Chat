package Client_Server;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

/**
 * 客户端网络逻辑（不含 UI）
 */
public class Client {

    private Socket socket = null;
    private OutputStream os = null;
    private InputStream in = null;
    private User user = null;
    private boolean running = false;

    // 回调接口：UI 层实现这个来接收消息和状态
    public interface Callback {
        void onMessage(String msg);        // 收到消息
        void onDisconnected(String reason); // 连接断开
    }

    private Callback callback;

    public Client(Callback callback) {
        this.callback = callback;
    }

    /**
     * 连接服务器并发送用户名登录，成功返回 true */
    public boolean login(String host, int port, String username) {
        this.user = new User(username);
        try {
            socket = new Socket(host, port);
            os = socket.getOutputStream();
            in = socket.getInputStream();
        } catch (IOException e) {
            return false;
        }

        // 发送 NAME:用户名
        sendRaw("NAME:" + username);

        // 等待服务器确认
        String result = receiveRaw();
        if (!"OK".equals(result)) {
            close();
            return false;
        }

        running = true;
        // 启动接收线程
        new Thread(() -> {
            while (running) {
                String msg = receiveRaw();
                if (msg == null) {
                    running = false;
                    callback.onDisconnected("与服务器断开连接");
                    break;
                }
                callback.onMessage(msg);
            }
        }).start();

        return true;
    }

    /** 发送聊天消息 */
    public void send(String text) {
        sendRaw(user + ": " + text);
    }

    /** 获取当前用户 */
    public User getUser() {
        return user;
    }

    /** 断开连接 */
    public void close() {
        running = false;
        try { if (in != null) in.close(); } catch (IOException ignored) {}
        try { if (os != null) os.close(); } catch (IOException ignored) {}
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
    }


    private void sendRaw(String mesg) {
        try {
            byte[] msg = mesg.getBytes();
            int len = msg.length;
            os.write((len >> 8) & 0xFF);
            os.write(len & 0xFF);
            os.write(msg);
            os.flush();
        } catch (IOException ignored) {}
    }

    private String receiveRaw() {
        try {
            int hi = in.read();
            if (hi == -1) return null;
            int lo = in.read();
            if (lo == -1) return null;
            int len = (hi << 8) | lo;

            byte[] ms = new byte[len];
            for (int i = 0; i < len; i++) {
                int b = in.read();
                if (b == -1) return null;
                ms[i] = (byte) b;
            }
            return new String(ms);
        } catch (IOException e) {
            return null;
        }
    }
}

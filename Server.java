package Client_Server;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class Server {
    ServerSocket ss = null;

    public static void main(String[] args) {
        Server server = new Server();
        server.init();

        CopyOnWriteArrayList<Socket> sockets = new CopyOnWriteArrayList<>();
        ConcurrentHashMap<String, Socket> userMap = new ConcurrentHashMap<>();

        // 线程：持续监听新连接
        new Thread(() -> {
            while (true) {
                System.out.println("等待连接...");
                Socket s = server.Listen();
                System.out.println("连接成功: " + s.getInetAddress());

                // 获取用户，不为空则加入
                User user = server.getUsername(s);
                if (user != null) {
                    sockets.add(s);
                    userMap.put(user.getUsername(), s);
                    System.out.println("当前连接数: " + sockets.size());
                    new Thread(() -> server.handleClient(s, sockets, userMap, user)).start();
                }
            }
        }).start();
    }

    public void init() {
        try {
            ss = new ServerSocket(55555);
            System.out.println("服务器启动，端口: 55555");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public Socket Listen() {
        try {
            return ss.accept();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 获取用户：读取客户端发来的登录消息，只要有用户名即可进入
     */
    public User getUsername(Socket s) {
        try {
            InputStream in = s.getInputStream();
            OutputStream os = s.getOutputStream();

            String loginMsg = receive(in, s);
            if (loginMsg == null || !loginMsg.startsWith("NAME:")) {
                send("FAIL", os);
                s.close();
                return null;
            }

            String username = loginMsg.substring(5).trim();
            if (username.isEmpty()) {
                send("FAIL", os);
                s.close();
                return null;
            }

            User user = new User(username);
            send("OK", os);
            System.out.println("用户 [" + user + "] 进入聊天室");
            return user;
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * 每个客户端独占一个线程：循环读消息，私聊或群聊转发
     */
    public void handleClient(Socket self, CopyOnWriteArrayList<Socket> sockets,
                             ConcurrentHashMap<String, Socket> userMap, User user) {
        try {
            InputStream in = self.getInputStream();

            // 广播加入消息
            broadcast(sockets, "[系统] " + user + " 加入了聊天室");

            while (true) {
                String msg = receive(in, self);
                if (msg == null) break;

                System.out.println("收到 [" + user + "] : " + msg);

                // 解析消息：格式为 "发送者: 内容"
                int colonIdx = msg.indexOf(": ");
                if (colonIdx > 0) {
                    String content = msg.substring(colonIdx + 2);
                    if (content.startsWith("@")) {
                        // ── 私聊：@用户名 消息内容 ──
                        int spaceIdx = content.indexOf(" ");
                        if (spaceIdx > 0) {
                            String targetName = content.substring(1, spaceIdx);
                            String privateMsg = content.substring(spaceIdx + 1);
                            Socket target = userMap.get(targetName);
                            if (target != null) {
                                try {
                                    send("[私聊] " + user + ": " + privateMsg, target.getOutputStream());
                                    send("[私聊→" + targetName + "] " + user + ": " + privateMsg, self.getOutputStream());
                                } catch (IOException ignored) {}
                            } else {
                                try {
                                    send("[系统] 用户 [" + targetName + "] 不存在或已离线", self.getOutputStream());
                                } catch (IOException ignored) {}
                            }
                        }
                    } else {
                        // ── 群聊：广播给所有人 ──
                        broadcast(sockets, msg);
                    }
                }
            }
        } catch (IOException e) {
            System.out.println(self.getInetAddress() + " 连接异常");
        } finally {
            sockets.remove(self);
            userMap.remove(user.getUsername());
            broadcast(sockets, "[系统] " + user + " 离开了聊天室");
            System.out.println("移除 " + self.getInetAddress() + "，当前连接数: " + sockets.size());
        }
    }

    private void broadcast(CopyOnWriteArrayList<Socket> sockets, String msg) {
        for (Socket target : sockets) {
            try {
                send(msg, target.getOutputStream());
            } catch (IOException e) {
                sockets.remove(target);
                try { target.close(); } catch (IOException ignored) {}
            }
        }
    }

    public void send(String msg, OutputStream os) throws IOException {
        byte[] data = msg.getBytes();
        int len = data.length;
        os.write((len >> 8) & 0xFF);
        os.write(len & 0xFF);
        os.write(data);
        os.flush();
    }
    public String receive(InputStream in, Socket s) throws IOException {
        int hi = in.read();
        if (hi == -1) return null;
        int lo = in.read();
        if (lo == -1) return null;
        int len = (hi << 8) | lo;

        byte[] buf = new byte[len];
        for (int i = 0; i < len; i++) {
            int b = in.read();
            if (b == -1) return null;
            buf[i] = (byte) b;
        }
        return new String(buf);
    }
}

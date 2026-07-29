package Client_Server;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.text.*;

/**
 * 客户端图形界面（纯 UI，网络逻辑在 Client 类）
 */
public class ClientUI extends JFrame implements Client.Callback {

    private Client client;


    private JPanel loginPanel;
    private JTextField userField;
    private JButton loginBtn;


    private JPanel chatPanel;
    private JTextPane chatArea;
    private JTextField inputField;
    private JButton sendBtn;

    private CardLayout cardLayout;
    private JPanel mainPanel;

    public ClientUI() {
        initUI();
    }


    private void initUI() {
        setTitle("小小聊天室");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(500, 450);
        setLocationRelativeTo(null);

        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);

        buildLoginPanel();
        buildChatPanel();

        mainPanel.add(loginPanel, "login");
        mainPanel.add(chatPanel, "chat");
        add(mainPanel);
    }

    private void buildLoginPanel() {
        loginPanel = new JPanel(new GridBagLayout());
        loginPanel.setBorder(BorderFactory.createTitledBorder("输入用户名进入聊天室"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 10, 5, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0;
        loginPanel.add(new JLabel("用户名:"), gbc);
        gbc.gridx = 1;
        userField = new JTextField(15);
        loginPanel.add(userField, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 2;
        loginBtn = new JButton("进入聊天室");
        loginPanel.add(loginBtn, gbc);

        // 事件
        loginBtn.addActionListener(e -> doLogin());
        userField.addActionListener(e -> doLogin());
    }

    private void buildChatPanel() {
        chatPanel = new JPanel(new BorderLayout(5, 5));
        chatPanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        chatArea = new JTextPane();
        chatArea.setEditable(false);
        chatPanel.add(new JScrollPane(chatArea), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(5, 0));
        inputField = new JTextField();
        sendBtn = new JButton("发送");
        bottom.add(inputField, BorderLayout.CENTER);
        bottom.add(sendBtn, BorderLayout.EAST);
        chatPanel.add(bottom, BorderLayout.SOUTH);

        // 事件
        sendBtn.addActionListener(e -> doSend());
        inputField.addActionListener(e -> doSend());
    }


    private void doLogin() {
        String user = userField.getText().trim();
        if (user.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请输入用户名", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // 禁用按钮，防止重复点击
        loginBtn.setEnabled(false);
        userField.setEnabled(false);
        loginBtn.setText("连接中...");

        // 在后台线程做网络连接，避免阻塞 EDT 导致界面卡死
        new Thread(() -> {
            client = new Client(this);
            boolean ok = client.login("127.0.0.1", 55555, user);

            SwingUtilities.invokeLater(() -> {
                if (ok) {
                    setTitle("小小聊天室 - " + client.getUser());
                    cardLayout.show(mainPanel, "chat");
                    inputField.requestFocus();
                } else {
                    loginBtn.setEnabled(true);
                    userField.setEnabled(true);
                    loginBtn.setText("进入聊天室");
                    JOptionPane.showMessageDialog(this, "无法连接服务器", "错误", JOptionPane.ERROR_MESSAGE);
                    client.close();
                }
            });
        }).start();
    }

    private void doSend() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;
        if (client != null) client.send(text);
        inputField.setText("");
        inputField.requestFocus();
    }


    @Override
    public void onMessage(String msg) {
        append(msg + "\n");
    }

    @Override
    public void onDisconnected(String reason) {
        append("[系统] " + reason + "\n");
    }


    private void append(String msg) {
        SwingUtilities.invokeLater(() -> {
            try {
                Document doc = chatArea.getDocument();
                doc.insertString(doc.getLength(), msg, null);
            } catch (BadLocationException ignored) {}
        });
    }


    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> new ClientUI().setVisible(true));
    }
}

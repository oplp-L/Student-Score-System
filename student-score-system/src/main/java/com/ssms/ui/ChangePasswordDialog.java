package com.ssms.ui;

import com.ssms.service.LoginService;
import com.ssms.util.SwingUtil;

import javax.swing.*;
import java.awt.*;

/**
 * 修改密码对话框（三种角色通用）。
 */
public class ChangePasswordDialog extends JDialog {

    private final JPasswordField oldField  = new JPasswordField(14);
    private final JPasswordField newField  = new JPasswordField(14);
    private final JPasswordField confField = new JPasswordField(14);
    private final String username;

    public ChangePasswordDialog(Frame owner, String username) {
        super(owner, "修改密码", true);
        this.username = username;
        setSize(360, 230);
        setResizable(false);
        SwingUtil.center(this);

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 5, 6, 5);
        gc.fill = GridBagConstraints.HORIZONTAL;

        gc.gridx = 0; gc.gridy = 0; root.add(new JLabel("原密码："), gc);
        gc.gridx = 1; root.add(oldField, gc);
        gc.gridx = 0; gc.gridy = 1; root.add(new JLabel("新密码："), gc);
        gc.gridx = 1; root.add(newField, gc);
        gc.gridx = 0; gc.gridy = 2; root.add(new JLabel("确认新密码："), gc);
        gc.gridx = 1; root.add(confField, gc);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 0));
        JButton ok = new JButton("确 定");
        JButton cancel = new JButton("取 消");
        btns.add(ok);
        btns.add(cancel);
        gc.gridx = 0; gc.gridy = 3; gc.gridwidth = 2;
        root.add(btns, gc);

        add(root);
        ok.addActionListener(e -> {
            String msg = new LoginService().changePassword(username,
                    new String(oldField.getPassword()),
                    new String(newField.getPassword()),
                    new String(confField.getPassword()));
            if (msg != null) {
                SwingUtil.error(this, msg);
            } else {
                SwingUtil.info(this, "密码修改成功，请牢记新密码！");
                dispose();
            }
        });
        cancel.addActionListener(e -> dispose());
    }
}

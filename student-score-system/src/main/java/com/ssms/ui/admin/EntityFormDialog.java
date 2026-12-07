package com.ssms.ui.admin;

import com.ssms.util.SwingUtil;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 通用表单对话框：按字段定义生成"标签 + 输入控件"，点击确定后由调用方读取输入值。
 * 用于管理员端新增 / 修改学生、教师、课程。
 */
public class EntityFormDialog extends JDialog {

    /** 字段类型 */
    public enum Kind { TEXT, READONLY, COMBO, EDITABLE_COMBO }

    /** 单个字段的定义 */
    public static class Field {
        final String label;
        final Object initValue;
        final Object[] options;
        final Function<Object, String> display;
        final Kind kind;

        private Field(String label, Object initValue, Object[] options,
                      Function<Object, String> display, Kind kind) {
            this.label = label;
            this.initValue = initValue;
            this.options = options;
            this.display = display;
            this.kind = kind;
        }

        /** 普通文本框 */
        public static Field text(String label, String initValue) {
            return new Field(label, initValue, null, null, Kind.TEXT);
        }

        /** 只读文本框（用于主键，如修改时的学号） */
        public static Field readonly(String label, String initValue) {
            return new Field(label, initValue, null, null, Kind.READONLY);
        }

        /** 下拉选择框 */
        public static Field combo(String label, Object initValue, Object[] options,
                                  Function<Object, String> display) {
            return new Field(label, initValue, options, display, Kind.COMBO);
        }

        /** 可输入的下拉框（既能选择已有项，也能直接输入新值） */
        public static Field editableCombo(String label, Object initValue, Object[] options) {
            return new Field(label, initValue, options, null, Kind.EDITABLE_COMBO);
        }
    }

    private final List<JComponent> editors = new ArrayList<>();
    private boolean confirmed;

    /**
     * @param owner  父窗口
     * @param title  对话框标题
     * @param fields 字段列表（按顺序显示）
     */
    public EntityFormDialog(Frame owner, String title, List<Field> fields) {
        super(owner, title, true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 6, 6, 6);
        gc.fill = GridBagConstraints.HORIZONTAL;

        for (int i = 0; i < fields.size(); i++) {
            Field f = fields.get(i);
            JLabel lb = new JLabel(f.label + "：");
            lb.setFont(SwingUtil.FONT);
            gc.gridx = 0;
            gc.gridy = i;
            gc.weightx = 0;
            root.add(lb, gc);

            JComponent editor = createEditor(f);
            gc.gridx = 1;
            gc.weightx = 1;
            root.add(editor, gc);
            editors.add(editor);
        }

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 4));
        JButton ok = SwingUtil.button("确 定", e -> {
            confirmed = true;
            dispose();
        });
        JButton cancel = SwingUtil.button("取 消", e -> dispose());
        getRootPane().setDefaultButton(ok);
        btns.add(ok);
        btns.add(cancel);
        gc.gridx = 0;
        gc.gridy = fields.size();
        gc.gridwidth = 2;
        gc.weightx = 0;
        gc.insets = new Insets(14, 6, 4, 6);
        root.add(btns, gc);

        add(root);
        pack();
        Dimension d = getSize();
        d.width = Math.max(d.width, 440);
        setSize(d);
        SwingUtil.center(this);
    }

    private JComponent createEditor(Field f) {
        if (f.kind == Kind.COMBO || f.kind == Kind.EDITABLE_COMBO) {
            @SuppressWarnings("unchecked")
            JComboBox<Object> box = new JComboBox<>(f.options == null ? new Object[]{null} : f.options);
            box.setFont(SwingUtil.FONT);
            box.setEditable(f.kind == Kind.EDITABLE_COMBO);
            box.setSelectedItem(f.initValue);
            if (f.display != null) {
                box.setRenderer((list, value, index, sel, foc) -> {
                    JLabel lb = new JLabel(value == null ? "" : f.display.apply(value));
                    lb.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
                    lb.setFont(SwingUtil.FONT);
                    return lb;
                });
            }
            return box;
        }
        JTextField tf = new JTextField(f.initValue == null ? "" : f.initValue.toString(), 18);
        tf.setFont(SwingUtil.FONT);
        tf.setEditable(f.kind == Kind.TEXT);
        if (!tf.isEditable()) {
            tf.setBackground(new Color(0xF2F3F5));
        }
        return tf;
    }

    /** 用户是否点击了"确定" */
    public boolean isConfirmed() {
        return confirmed;
    }

    /** 第 i 个字段的输入值（下拉框返回选中对象，文本框返回字符串） */
    public Object value(int i) {
        JComponent e = editors.get(i);
        if (e instanceof JComboBox) {
            Object v = ((JComboBox<?>) e).getSelectedItem();
            return v == null ? "" : v;
        }
        return ((JTextField) e).getText().trim();
    }

    /** 第 i 个字段的文本值 */
    public String text(int i) {
        return String.valueOf(value(i)).trim();
    }
}

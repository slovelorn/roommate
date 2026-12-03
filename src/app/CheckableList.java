package app;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;

/**
 * 체크박스로 여러 항목을 골라 삭제할 수 있는 목록 (룸메이트·품목 목록에 사용).
 *
 * 평소 : 일반 목록 + [삭제하기] 버튼
 * [삭제하기]를 누르면 (삭제 모드) : 각 항목 앞에 체크박스가 나타나고 버튼이 [삭제 취소]로 바뀜,
 *                               추가 버튼(즐겨찾기 등)은 숨겨서 삭제 중이라는 것을 분명히 보여 줌
 * 하나 이상 체크하면 : 빨간 글씨의 [N개 삭제] 버튼이 나타나고, 체크한 항목은 붉은 배경으로 강조됨
 *
 * 목록에는 항목 이름(키)을 넣고, 화면에 보여 줄 글자는 setLabeler로 바꿀 수 있다. (예: "★ 휴지  [생필품]")
 * addExtraButton으로 왼쪽 아래에 버튼을 더 둘 수 있다. (예: 품목의 카테고리 변경)
 * setIconClickHandler로 항목 맨 앞 아이콘(예: ☆/★)을 클릭했을 때의 동작을 정할 수 있다. (예: 즐겨찾기 켜고 끄기)
 */
public class CheckableList extends JPanel {

    private static final Color CHECKED_BACKGROUND = new Color(255, 228, 228);

    private DefaultListModel<String> model = new DefaultListModel<>();
    private JList<String> list = new JList<>(model);
    private Set<String> checked = new LinkedHashSet<>();
    private boolean selectMode;

    private JLabel hintLabel = new JLabel(" ");
    private JButton deleteButton = new JButton("삭제");
    private JButton selectButton = new JButton("삭제하기");
    private JPanel extraButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
    private Function<String, String> labeler = value -> value;   // 화면 표시용 글자
    private Consumer<String> iconClickHandler;                    // 맨 앞 아이콘 클릭 시 동작 (없으면 null)

    /**
     * @param onDelete [N개 삭제]를 눌렀을 때 체크한 항목 목록을 받아 실제 삭제를 처리하는 코드
     */
    public CheckableList(Consumer<List<String>> onDelete) {
        setLayout(new BorderLayout(0, 5));

        list.setCellRenderer(new CheckRenderer());
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int index = list.locationToIndex(e.getPoint());
                if (index < 0 || !list.getCellBounds(index, index).contains(e.getPoint())) {
                    return;
                }
                if (selectMode) {
                    toggle(model.get(index));
                } else if (iconClickHandler != null && isOnIcon(e.getX(), index)) {
                    iconClickHandler.accept(model.get(index)); // 예: ☆ 클릭 → 즐겨찾기
                }
            }
        });

        selectButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setSelectMode(!selectMode);
            }
        });
        deleteButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!checked.isEmpty()) {
                    onDelete.accept(new ArrayList<>(checked));
                }
            }
        });

        hintLabel.setForeground(Color.GRAY);
        deleteButton.setForeground(new Color(200, 30, 30)); // 되돌릴 수 없는 동작이라 빨간 글씨
        JPanel selectButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        selectButtons.add(hintLabel);
        selectButtons.add(deleteButton);
        selectButtons.add(selectButton);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(extraButtons, BorderLayout.WEST);
        bottom.add(selectButtons, BorderLayout.EAST);

        add(new JScrollPane(list), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        updateButtons();
    }

    /** 화면에 보여 줄 글자를 정하는 방법을 지정한다. (목록의 값 자체는 그대로) */
    public void setLabeler(Function<String, String> labeler) {
        this.labeler = labeler;
        list.repaint();
    }

    /** 항목 맨 앞 아이콘(표시 글자의 첫 글자)을 클릭했을 때의 동작을 정한다. */
    public void setIconClickHandler(Consumer<String> handler) {
        this.iconClickHandler = handler;
    }

    /** 목록에 마우스를 올렸을 때 보여 줄 안내 문구 */
    public void setListToolTip(String text) {
        list.setToolTipText(text);
    }

    /** 평소 모드에서 클릭해 고른 항목이 바뀔 때마다 실행할 동작 (예: 버튼 켜고 끄기) */
    public void addSelectionListener(Runnable listener) {
        list.addListSelectionListener(e -> listener.run());
    }

    /** 클릭한 위치가 그 항목 표시 글자의 첫 글자(아이콘) 위인지 */
    private boolean isOnIcon(int x, int index) {
        String label = labeler.apply(model.get(index));
        if (label.isEmpty()) {
            return false;
        }
        int iconWidth = list.getFontMetrics(list.getFont()).stringWidth(label.substring(0, 1));
        int left = list.getCellBounds(index, index).x;
        return x <= left + iconWidth + 6; // 셀 안쪽 여백까지 포함
    }

    /** 목록 아래 왼쪽에 버튼을 추가한다. */
    public void addExtraButton(JButton button) {
        extraButtons.add(button);
    }

    /** 평소 모드에서 클릭해 고른 항목 (선택 모드이거나 고른 항목이 없으면 null) */
    public String getSelectedValue() {
        return selectMode ? null : list.getSelectedValue();
    }

    /** 해당 항목을 골라 둔다. (목록을 다시 채운 뒤 고른 항목을 유지할 때 사용) */
    public void selectValue(String value) {
        list.setSelectedValue(value, true);
    }

    /** 목록 내용을 바꾼다. (선택 모드는 해제됨) */
    public void setItems(List<String> items) {
        model.clear();
        for (String item : items) {
            model.addElement(item);
        }
        setSelectMode(false);
    }

    /** 선택 모드를 켜고 끈다. 끌 때는 체크한 항목을 모두 해제한다. */
    public void setSelectMode(boolean on) {
        selectMode = on;
        checked.clear();
        list.clearSelection();
        updateButtons();
    }

    private void toggle(String item) {
        if (checked.contains(item)) {
            checked.remove(item);
        } else {
            checked.add(item);
        }
        list.clearSelection();
        updateButtons();
    }

    private void updateButtons() {
        selectButton.setText(selectMode ? "삭제 취소" : "삭제하기");
        deleteButton.setText(checked.size() + "개 삭제");
        deleteButton.setVisible(selectMode && !checked.isEmpty());
        hintLabel.setText(selectMode && checked.isEmpty() ? "삭제할 항목을 체크하세요" : " ");
        extraButtons.setVisible(!selectMode); // 삭제 모드에서는 즐겨찾기 등 다른 버튼을 숨김
        list.repaint();
        revalidate();
    }

    /** 선택 모드일 때는 체크박스로, 평소에는 일반 글자로 항목을 그린다. */
    private class CheckRenderer implements ListCellRenderer<String> {
        private DefaultListCellRenderer normal = new DefaultListCellRenderer();
        private JCheckBox box = new JCheckBox();

        @Override
        public Component getListCellRendererComponent(JList<? extends String> list, String value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            String label = labeler.apply(value);
            if (!selectMode) {
                return normal.getListCellRendererComponent(list, label, index, isSelected, cellHasFocus);
            }
            boolean isChecked = checked.contains(value);
            box.setText(label);
            box.setSelected(isChecked);
            box.setOpaque(true);
            box.setBackground(isChecked ? CHECKED_BACKGROUND : list.getBackground());
            box.setForeground(list.getForeground());
            box.setFont(list.getFont());
            return box;
        }
    }
}
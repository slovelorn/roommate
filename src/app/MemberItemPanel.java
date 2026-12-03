package app;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;

import model.Item;

/**
 * [룸메이트·품목] 탭.
 * 화면을 좌우로 나누어 왼쪽은 룸메이트, 오른쪽은 공동 생필품 품목을 등록·삭제한다.
 * 품목은 카테고리를 먼저 고른 뒤 등록하고, 목록은 카테고리 순으로 "★ 이름  [카테고리]" 형태로 보여 준다.
 * 품목 앞의 ☆/★를 누르면 즐겨찾기를 켜고 끄고, 품목을 클릭한 뒤 [카테고리 변경]으로 카테고리를 바꿀 수 있다.
 * ([카테고리 변경]은 품목을 클릭하기 전에는 꺼져 있음)
 * 삭제는 [선택] → 체크박스로 고르기 → [선택 삭제] 순서로 진행한다. (CheckableList)
 * 룸메이트나 품목을 삭제해도 기존 구매 기록은 그대로 남는다.
 */
public class MemberItemPanel extends JPanel implements Refreshable {

    private AppData data;
    private Runnable onDataChanged;

    private JTextField memberField = new JTextField(12);
    private CheckableList memberList = new CheckableList(names -> deleteMembers(names));

    private JComboBox<String> categoryCombo = new JComboBox<>(Item.CATEGORIES.toArray(new String[0]));
    private JTextField itemField = new JTextField(10);
    private CheckableList itemList = new CheckableList(names -> deleteItems(names));
    private JButton categoryButton = new JButton("카테고리 변경");

    public MemberItemPanel(AppData data, Runnable onDataChanged) {
        this.data = data;
        this.onDataChanged = onDataChanged;

        setLayout(new GridLayout(1, 2, 10, 0));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 등록 버튼 클릭 또는 입력칸에서 Enter 시 등록
        ActionListener memberAdd = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                registerMember();
            }
        };
        ActionListener itemAdd = new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                registerItem();
            }
        };

        add(createSection("룸메이트", memberField, memberList, memberAdd));
        add(createSection("공동 생필품 품목", itemField, itemList, itemAdd, categoryCombo));

        // 품목 목록 : "★ 휴지  [생필품]" / "☆ 물티슈  [생필품]" 형태로 표시
        itemList.setLabeler(name -> {
            Item item = data.getItem(name);
            if (item == null) {
                return name;
            }
            return (item.isFavorite() ? "★ " : "☆ ") + name + "  [" + item.getCategory() + "]";
        });
        // ☆/★를 누르면 바로 즐겨찾기 켜고 끄기 (Gmail 별표처럼)
        itemList.setIconClickHandler(name -> toggleFavorite(name));
        itemList.setListToolTip("☆를 누르면 즐겨찾기, 품목을 클릭한 뒤 [카테고리 변경]으로 카테고리 변경");

        // 카테고리 변경 : 품목을 클릭하기 전에는 꺼져 있음
        categoryButton.setEnabled(false);
        categoryButton.setToolTipText("품목을 먼저 클릭하세요.");
        categoryButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeCategory();
            }
        });
        itemList.addExtraButton(categoryButton);
        itemList.addSelectionListener(() -> updateCategoryButton());
    }

    /** 품목을 클릭했을 때만 [카테고리 변경]을 켠다. */
    private void updateCategoryButton() {
        boolean selected = itemList.getSelectedValue() != null;
        categoryButton.setEnabled(selected);
        categoryButton.setToolTipText(selected ? "위에서 고른 카테고리로 바꿉니다." : "품목을 먼저 클릭하세요.");
    }

    /** [(앞쪽 입력) + 입력칸 + 등록 버튼] 과 [체크박스 목록] 으로 구성된 영역 하나를 만든다. */
    private JPanel createSection(String title, JTextField field, CheckableList list, ActionListener addAction,
                                 JComponent... before) {
        JPanel panel = new JPanel(new BorderLayout(0, 5));
        panel.setBorder(BorderFactory.createTitledBorder(title));

        JPanel inputPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton addButton = new JButton("등록");
        field.addActionListener(addAction);
        addButton.addActionListener(addAction);
        for (JComponent c : before) {
            inputPanel.add(c);     // 예: 품목의 카테고리 선택
        }
        inputPanel.add(field);
        inputPanel.add(addButton);

        panel.add(inputPanel, BorderLayout.NORTH);
        panel.add(list, BorderLayout.CENTER);
        return panel;
    }

    private void registerMember() {
        String name = memberField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "이름을 입력하세요.");
            return;
        }
        if (name.contains(",")) {
            // 구매 기록의 참여자를 쉼표로 이어 저장하므로 이름에 쉼표가 있으면 구분할 수 없음
            JOptionPane.showMessageDialog(this, "이름에 쉼표(,)는 사용할 수 없습니다.");
            return;
        }
        if (data.hasMember(name)) {
            JOptionPane.showMessageDialog(this, "이미 등록된 룸메이트입니다.");
            return;
        }
        if (!data.addMember(name)) {
            return; // DB 연결 문제로 막힘 : 입력한 이름은 그대로 둠
        }
        memberField.setText("");
        refresh();
        onDataChanged.run();
    }

    private void registerItem() {
        String name = itemField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "품목명을 입력하세요.");
            return;
        }
        if (data.hasItem(name)) {
            JOptionPane.showMessageDialog(this, "이미 등록된 품목입니다.");
            return;
        }
        String category = (String) categoryCombo.getSelectedItem();
        if (!data.addItem(name, category)) {
            return; // DB 연결 문제로 막힘 : 입력한 품목명은 그대로 둠
        }
        itemField.setText("");
        refresh();
        itemList.selectValue(name);
        onDataChanged.run();
    }

    /** 품목의 즐겨찾기를 켜고 끈다. (목록에서 ☆/★를 눌렀을 때) */
    private void toggleFavorite(String name) {
        Item item = data.getItem(name);
        if (item == null) {
            return;
        }
        if (!data.setFavorite(name, !item.isFavorite())) {
            return;
        }
        refresh();
        itemList.selectValue(name);
        onDataChanged.run();
    }

    /** 목록에서 클릭한 품목의 카테고리를 위 카테고리 선택값으로 바꾼다. */
    private void changeCategory() {
        String name = itemList.getSelectedValue();
        if (name == null) {
            return; // 품목을 고르지 않으면 버튼이 꺼져 있음
        }
        String category = (String) categoryCombo.getSelectedItem();
        if (category.equals(data.getCategoryOf(name))) {
            JOptionPane.showMessageDialog(this, "'" + name + "'은(는) 이미 [" + category + "] 카테고리입니다.\n위에서 바꿀 카테고리를 먼저 고르세요.");
            return;
        }
        if (!data.setCategory(name, category)) {
            return;
        }
        refresh();
        itemList.selectValue(name);
        onDataChanged.run();
    }

    private void deleteMembers(List<String> names) {
        // 미정산 기록의 구매자(받을 돈이 있음)나 참여자(낼 돈이 있음)를 삭제하면 정산이 틀어진다.
        List<String> blocked = new ArrayList<>();
        for (String name : names) {
            int count = data.countUnsettledInvolving(name);
            if (count > 0) {
                blocked.add(name + " (결제 또는 참여한 미정산 기록 " + count + "건)");
            }
        }
        if (!blocked.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "다음 룸메이트는 결제했거나 참여한 미정산 구매 기록이 있어 삭제할 수 없습니다.\n\n"
                            + toLines(blocked)
                            + "\n[정산] 탭에서 정산을 완료한 뒤 삭제하세요.",
                    "삭제할 수 없음", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String message = "다음 룸메이트 " + names.size() + "명을 삭제할까요?\n\n" + toLines(names);
        int unsettledCount = data.getUnsettledPurchases().size();
        if (unsettledCount > 0) {
            message += "\n미정산 구매 기록 " + unsettledCount + "건은 남은 인원으로 나누어 다시 계산됩니다."
                    + "\n(이사 등으로 나가는 경우, 먼저 정산을 완료한 뒤 삭제하세요.)";
        }
        if (!confirm(message)) {
            return;
        }
        if (!data.removeMembers(names)) {
            return;
        }
        refresh();
        onDataChanged.run();
    }

    private void deleteItems(List<String> names) {
        String message = "다음 품목 " + names.size() + "개를 삭제할까요?\n\n" + toLines(names);
        int purchaseCount = 0;
        for (String name : names) {
            purchaseCount += data.countPurchasesOf(name);
        }
        if (purchaseCount > 0) {
            message += "\n이 품목들의 구매 기록 " + purchaseCount + "건은 정산과 기록 보관을 위해 그대로 남습니다."
                    + "\n(소진 예측 목록에서만 빠집니다.)";
        }
        if (!confirm(message)) {
            return;
        }
        if (!data.removeItems(names)) {
            return;
        }
        refresh();
        onDataChanged.run();
    }

    /** 목록을 "- 항목" 형태의 여러 줄 문자열로 만든다. (삭제 대상을 명확히 보여주기 위함) */
    private String toLines(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (String v : values) {
            sb.append("  - ").append(v).append("\n");
        }
        return sb.toString();
    }

    private boolean confirm(String message) {
        int answer = JOptionPane.showConfirmDialog(this, message, "삭제 확인", JOptionPane.YES_NO_OPTION);
        return answer == JOptionPane.YES_OPTION;
    }

    @Override
    public void refresh() {
        memberList.setItems(data.getMembers());
        // 품목은 카테고리 순서대로 모아서 표시 (같은 카테고리 안에서는 등록 순서)
        List<String> itemNames = new ArrayList<>();
        for (String category : Item.CATEGORIES) {
            for (Item item : data.getItems()) {
                if (item.getCategory().equals(category)) {
                    itemNames.add(item.getName());
                }
            }
        }
        itemList.setItems(itemNames);
        updateCategoryButton();
    }
}
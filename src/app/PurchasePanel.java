package app;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

import llm.NlInputPanel;
import model.Item;
import model.Purchase;

/**
 * [구매 기록] 탭.
 * - 맨 위 : 말로 입력하기 (LLM이 문장을 분석해 아래 입력 폼을 자동으로 채움, llm 패키지)
 * - 가운데 : 구매 기록 입력 폼 (품목·구매자는 콤보박스, 물품을 함께 쓰는 사람(참여자)은 체크박스로 선택)
 *           · 즐겨찾기 품목은 버튼으로 표시 → 누르면 품목과 최근 구매의 금액·참여자가 채워짐
 *           · 카테고리를 고르면 그 카테고리의 품목만 품목 목록에 표시
 *           · 품목 목록은 즐겨찾기 → 구매 횟수가 많은 순으로 정렬 (자주 사는 품목이 위로)
 * - 아래 : 구매 기록 표 (JTable, 열 제목을 클릭하면 정렬)
 *          · 기본은 미정산 기록만 표시, [정산 완료 기록도 보기]를 체크하면 정산 완료 기록도 회색으로 표시
 *            (정산 완료 기록은 송금의 근거이자 소진 예측 데이터라 삭제하지 않고 화면에서만 숨김)
 *
 * 삭제 방식 : [삭제하기]를 누르면 표 맨 앞에 체크박스 열이 나타나고, 하나 이상 체크하면 빨간 [N건 삭제] 버튼이 나타난다.
 *            체크한 행은 붉은 배경으로 강조되며, 이미 정산된 기록은 체크할 수 없다.
 */
public class PurchasePanel extends JPanel implements Refreshable {

    private AppData data;
    private Runnable onDataChanged;

    private static final String ALL_CATEGORIES = "전체";

    private JComboBox<String> categoryCombo = new JComboBox<>();
    private JComboBox<String> itemCombo = new JComboBox<>();
    private JPanel favoritePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0)); // 즐겨찾기 빠른 선택 버튼
    private JComboBox<String> buyerCombo = new JComboBox<>();
    private JTextField costField = new JTextField(8);
    private JTextField dateField = new JTextField(10);

    // 참여자(이 물품을 함께 쓰고 금액을 나눠 낼 사람) 선택 : 룸메이트마다 체크박스 하나 (기본 전원 체크)
    private JPanel participantBoxPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
    private Map<String, JCheckBox> participantBoxes = new LinkedHashMap<>();

    private static final int CHECK_COLUMN = 0;   // 체크박스 열 번호
    private static final Color CHECKED_BACKGROUND = new Color(255, 228, 228);
    private static final Color SETTLED_FOREGROUND = new Color(150, 150, 150);

    private DefaultTableModel tableModel;
    private JTable table;
    private TableColumn checkColumn;               // 선택 모드에서만 보이는 체크박스 열
    private List<Purchase> rowPurchases = new ArrayList<>(); // 표의 각 행에 해당하는 구매 기록 (삭제 시 사용)

    private boolean selectMode;
    private JButton selectButton = new JButton("삭제하기");
    private JButton deleteButton = new JButton("삭제");
    private JLabel selectHintLabel = new JLabel(" ");
    private JCheckBox showSettledBox = new JCheckBox("정산 완료 기록도 보기"); // 기본은 미정산 기록만 표시
    private JLabel recordCountLabel = new JLabel(" ");
    private NlInputPanel nlInputPanel;

    public PurchasePanel(AppData data, Runnable onDataChanged) {
        this.data = data;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 말로 입력하기 : 분석 결과는 저장하지 않고 아래 입력 폼만 채운다
        nlInputPanel = new NlInputPanel(
                () -> getItemNames(),
                () -> data.getMembers(),
                p -> fillForm(p.item(), p.buyer(), p.price(), p.date()));

        JPanel inputArea = new JPanel(new BorderLayout(0, 5));
        inputArea.add(nlInputPanel, BorderLayout.NORTH);
        inputArea.add(createFormPanel(), BorderLayout.CENTER);

        add(inputArea, BorderLayout.NORTH);
        add(createTablePanel(), BorderLayout.CENTER);
    }

    /** 등록된 품목 이름 목록 (LLM에게 이 중에서 고르도록 알려줌) */
    private List<String> getItemNames() {
        List<String> names = new ArrayList<>();
        for (Item item : data.getItems()) {
            names.add(item.getName());
        }
        return names;
    }

    private JPanel createFormPanel() {
        JPanel form = new JPanel(new GridLayout(4, 1));
        form.setBorder(BorderFactory.createTitledBorder("구매 기록 입력"));

        // 즐겨찾기 빠른 선택
        JPanel favoriteRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        favoriteRow.add(new JLabel("즐겨찾기"));
        favoriteRow.add(favoritePanel);

        // 카테고리 → 품목 순서로 선택
        categoryCombo.addItem(ALL_CATEGORIES);
        for (String c : Item.CATEGORIES) {
            categoryCombo.addItem(c);
        }
        categoryCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                reloadItemCombo();
            }
        });

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.add(new JLabel("카테고리"));
        row1.add(categoryCombo);
        row1.add(new JLabel("   품목"));
        row1.add(itemCombo);
        row1.add(new JLabel("   구매자"));
        row1.add(buyerCombo);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.add(new JLabel("금액"));
        row2.add(costField);
        row2.add(new JLabel("원    구매일(YYYY-MM-DD)"));
        row2.add(dateField);

        JButton addButton = new JButton("구매 기록 추가");
        addButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                addPurchase();
            }
        });
        row2.add(addButton);

        form.add(favoriteRow);
        form.add(row1);
        JPanel participantRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        participantRow.add(new JLabel("사용하는 사람"));
        participantRow.add(participantBoxPanel);
        JButton allButton = new JButton("전원");
        allButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                for (JCheckBox box : participantBoxes.values()) {
                    box.setSelected(true);
                }
            }
        });
        participantRow.add(allButton);

        form.add(participantRow);
        form.add(row2);
        return form;
    }

    private JPanel createTablePanel() {
        String[] columns = {"선택", "구매일", "품목", "구매자", "금액(원)", "참여자", "정산"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                // 선택 모드에서 체크박스 열만 수정 가능, 이미 정산된 기록은 체크할 수 없음
                return column == CHECK_COLUMN && selectMode && !rowPurchases.get(row).isSettled();
            }

            @Override
            public Class<?> getColumnClass(int column) {
                if (column == CHECK_COLUMN) {
                    return Boolean.class;   // 체크박스로 표시
                }
                return column == 4 ? Integer.class : String.class; // 금액은 숫자로 정렬되도록
            }
        };
        tableModel.addTableModelListener(e -> updateSelectionBar());

        table = new JTable(tableModel);
        table.setAutoCreateRowSorter(true); // 열 제목 클릭 시 정렬
        table.setDefaultRenderer(Boolean.class, new CheckBoxRenderer());
        table.setDefaultRenderer(String.class, new RowRenderer());
        table.setDefaultRenderer(Integer.class, new RowRenderer());

        // 선택 모드에서는 행의 아무 곳이나 클릭해도 체크되도록
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int viewRow = table.rowAtPoint(e.getPoint());
                int viewColumn = table.columnAtPoint(e.getPoint());
                if (!selectMode || viewRow < 0
                        || table.convertColumnIndexToModel(viewColumn) == CHECK_COLUMN) {
                    return; // 체크박스 칸은 체크박스가 직접 처리
                }
                int modelRow = table.convertRowIndexToModel(viewRow);
                if (!rowPurchases.get(modelRow).isSettled()) {
                    boolean now = Boolean.TRUE.equals(tableModel.getValueAt(modelRow, CHECK_COLUMN));
                    tableModel.setValueAt(!now, modelRow, CHECK_COLUMN);
                }
            }
        });

        // 체크박스 열은 평소에는 숨겨 둔다
        checkColumn = table.getColumnModel().getColumn(CHECK_COLUMN);
        checkColumn.setMaxWidth(45);
        table.removeColumn(checkColumn);

        selectButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setSelectMode(!selectMode);
            }
        });
        deleteButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                deleteCheckedPurchases();
            }
        });
        selectHintLabel.setForeground(Color.GRAY);
        deleteButton.setForeground(new Color(200, 30, 30)); // 되돌릴 수 없는 동작이라 빨간 글씨

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(selectHintLabel);
        bottom.add(deleteButton);
        bottom.add(selectButton);

        // 정산 완료 기록은 기본으로 숨기고, 필요할 때만 회색으로 함께 표시
        showSettledBox.setToolTipText("정산 완료 기록은 삭제하지 않고 숨겨 둡니다. 정산 열을 누르면 회차(정산일)별로 모아 볼 수 있습니다.");
        showSettledBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                refreshTable();
            }
        });
        recordCountLabel.setForeground(Color.GRAY);
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(showSettledBox);
        top.add(recordCountLabel);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("구매 기록 (날짜순)"));
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);

        updateSelectionBar();
        return panel;
    }

    /** 선택 모드를 켜고 끈다. 켜면 체크박스 열이 나타나고, 끄면 체크를 모두 해제하고 숨긴다. */
    private void setSelectMode(boolean on) {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        if (on && !selectMode) {
            table.addColumn(checkColumn);
            table.moveColumn(table.getColumnCount() - 1, 0); // 맨 앞으로
        } else if (!on && selectMode) {
            table.removeColumn(checkColumn);
        }
        selectMode = on;
        for (int row = 0; row < tableModel.getRowCount(); row++) {
            tableModel.setValueAt(Boolean.FALSE, row, CHECK_COLUMN);
        }
        table.clearSelection();
        table.setRowSelectionAllowed(!on); // 선택 모드에서는 파란 행 선택 대신 체크박스로만 고름
        updateSelectionBar();
    }

    /** 체크한 행 목록 (표의 모델 기준) */
    private List<Purchase> getCheckedPurchases() {
        List<Purchase> result = new ArrayList<>();
        for (int row = 0; row < tableModel.getRowCount(); row++) {
            if (Boolean.TRUE.equals(tableModel.getValueAt(row, CHECK_COLUMN))) {
                result.add(rowPurchases.get(row));
            }
        }
        return result;
    }

    private void updateSelectionBar() {
        int count = getCheckedPurchases().size();
        selectButton.setText(selectMode ? "삭제 취소" : "삭제하기");
        deleteButton.setText(count + "건 삭제");
        deleteButton.setVisible(selectMode && count > 0);
        if (selectMode && count == 0) {
            selectHintLabel.setText("삭제할 기록을 체크하세요 (정산 완료 기록은 삭제 불가)");
        } else {
            selectHintLabel.setText(" ");
        }
        table.repaint();
    }

    private boolean isSettledRow(int viewRow) {
        return rowPurchases.get(table.convertRowIndexToModel(viewRow)).isSettled();
    }

    private boolean isCheckedRow(int viewRow) {
        return Boolean.TRUE.equals(tableModel.getValueAt(table.convertRowIndexToModel(viewRow), CHECK_COLUMN));
    }

    /** 체크박스 칸 : 정산된 기록은 비활성화된 체크박스로 그림 */
    private class CheckBoxRenderer extends JCheckBox implements TableCellRenderer {
        CheckBoxRenderer() {
            setHorizontalAlignment(SwingConstants.CENTER);
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            setSelected(Boolean.TRUE.equals(value));
            setEnabled(!isSettledRow(row));
            setBackground(isCheckedRow(row) ? CHECKED_BACKGROUND : table.getBackground());
            return this;
        }
    }

    /** 일반 칸 : 금액은 쉼표로 표시, 체크한 행은 붉은 배경, 정산 완료 기록은 회색 글씨 */
    private class RowRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            setHorizontalAlignment(value instanceof Integer ? SwingConstants.RIGHT : SwingConstants.LEFT);
            if (value instanceof Integer) {
                setText(String.format("%,d", (Integer) value)); // 금액은 세 자리마다 쉼표 (값은 숫자 그대로라 정렬도 숫자 기준)
            }
            if (!isSelected) {
                setBackground(isCheckedRow(row) ? CHECKED_BACKGROUND : table.getBackground());
                setForeground(isSettledRow(row) ? SETTLED_FOREGROUND : table.getForeground());
            }
            return this;
        }
    }

    private void addPurchase() {
        if (data.getMembers().isEmpty()) {
            JOptionPane.showMessageDialog(this, "먼저 룸메이트를 등록하세요. ([룸메이트·품목] 탭)");
            return;
        }
        if (data.getItems().isEmpty()) {
            JOptionPane.showMessageDialog(this, "먼저 품목을 등록하세요. ([룸메이트·품목] 탭)");
            return;
        }

        String itemName = (String) itemCombo.getSelectedItem();
        String buyer = (String) buyerCombo.getSelectedItem();

        int cost;
        try {
            cost = Integer.parseInt(costField.getText().trim());
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "금액은 숫자로 입력하세요.");
            return;
        }
        if (cost <= 0) {
            JOptionPane.showMessageDialog(this, "금액은 0보다 커야 합니다.");
            return;
        }

        String dateInput = dateField.getText().trim();
        LocalDate date;
        try {
            date = dateInput.isEmpty() ? LocalDate.now() : LocalDate.parse(dateInput);
        } catch (DateTimeParseException e) {
            JOptionPane.showMessageDialog(this, "날짜 형식이 올바르지 않습니다. (예: 2026-10-13)");
            return;
        }

        List<String> participants = new ArrayList<>();
        for (Map.Entry<String, JCheckBox> entry : participantBoxes.entrySet()) {
            if (entry.getValue().isSelected()) {
                participants.add(entry.getKey());
            }
        }
        if (participants.isEmpty()) {
            JOptionPane.showMessageDialog(this, "이 물품을 사용하는 사람을 한 명 이상 선택하세요.");
            return;
        }

        // 참여자를 이름으로 저장 → 나중에 들어온 룸메이트는 이전 구매를 부담하지 않음
        if (!data.addPurchase(new Purchase(itemName, buyer, cost, date, participants))) {
            return; // DB 연결 문제로 막힘 : 입력한 내용은 그대로 둠
        }
        refresh();
        refreshParticipantBoxes(true); // 다음 입력을 위해 다시 전원 선택
        costField.setText("");
        dateField.setText(LocalDate.now().toString());
        nlInputPanel.clear();
        onDataChanged.run();
    }

    /** 체크한 구매 기록을 삭제한다. (정산된 기록은 체크할 수 없으므로 미정산 기록만 대상) */
    private void deleteCheckedPurchases() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        List<Purchase> targets = getCheckedPurchases();
        if (targets.isEmpty()) {
            return;
        }

        // 삭제 대상을 한눈에 확인할 수 있도록 목록으로 보여줌
        StringBuilder sb = new StringBuilder("다음 구매 기록 " + targets.size() + "건을 삭제할까요?\n\n");
        int shown = 0;
        for (Purchase p : targets) {
            if (shown == 10) {
                sb.append("  ... 외 ").append(targets.size() - 10).append("건\n");
                break;
            }
            sb.append("  - ").append(p.getDate()).append("  ").append(p.getItemName()).append("  ")
              .append(p.getBuyer()).append("  ").append(String.format("%,d", p.getCost())).append("원\n");
            shown++;
        }

        int answer = JOptionPane.showConfirmDialog(this, sb.toString(), "삭제 확인", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        if (!data.removePurchases(targets)) {
            return;
        }
        refreshTable();
        setSelectMode(false);
        onDataChanged.run();
    }

    /**
     * 입력 폼을 주어진 값으로 채운다. (사용자가 확인 후 [구매 기록 추가]를 눌러야 저장됨)
     * LLM이 알아내지 못한 값(null)은 건드리지 않고 그대로 둔다.
     */
    public void fillForm(String itemName, String buyer, Integer cost, LocalDate date) {
        if (itemName != null) {
            showItem(itemName);
        }
        if (buyer != null) {
            buyerCombo.setSelectedItem(buyer);
        }
        if (cost != null) {
            costField.setText(String.valueOf(cost));
        }
        if (date != null) {
            dateField.setText(date.toString());
        }
    }

    @Override
    public void refresh() {
        // 콤보박스 목록 갱신 (기존에 선택한 값은 유지)
        reloadItemCombo();
        refreshFavoriteButtons();

        Object selectedBuyer = buyerCombo.getSelectedItem();
        buyerCombo.removeAllItems();
        for (String m : data.getMembers()) {
            buyerCombo.addItem(m);
        }
        if (selectedBuyer != null) {
            buyerCombo.setSelectedItem(selectedBuyer);
        }
        refreshParticipantBoxes(false);

        if (dateField.getText().isBlank()) {
            dateField.setText(LocalDate.now().toString()); // 기본값: 오늘 날짜
        }
        refreshTable();
        setSelectMode(false);
    }

    /** 현재 카테고리의 품목으로 품목 목록을 다시 채운다. (자주 사는 순, 기존에 고른 품목은 유지) */
    private void reloadItemCombo() {
        Object selected = itemCombo.getSelectedItem();
        String category = (String) categoryCombo.getSelectedItem();
        List<String> names = data.getItemNamesForPurchase(ALL_CATEGORIES.equals(category) ? null : category);
        itemCombo.removeAllItems();
        for (String name : names) {
            itemCombo.addItem(name);
        }
        if (selected != null && names.contains(selected)) {
            itemCombo.setSelectedItem(selected);
        }
    }

    /** 해당 품목을 품목 목록에서 고른다. 지금 카테고리에 없으면 그 품목의 카테고리로 바꾼다. */
    private void showItem(String itemName) {
        if (!data.hasItem(itemName)) {
            return;
        }
        String category = data.getCategoryOf(itemName);
        String current = (String) categoryCombo.getSelectedItem();
        if (!ALL_CATEGORIES.equals(current) && !category.equals(current)) {
            categoryCombo.setSelectedItem(category); // reloadItemCombo가 함께 실행됨
        }
        itemCombo.setSelectedItem(itemName);
    }

    /** 즐겨찾기 품목 버튼을 다시 만든다. */
    private void refreshFavoriteButtons() {
        favoritePanel.removeAll();
        List<String> favorites = data.getFavoriteItemNames();
        if (favorites.isEmpty()) {
            JLabel hint = new JLabel("즐겨찾기한 품목이 없습니다. ([룸메이트·품목] 탭에서 품목 앞의 ☆를 누르세요)");
            hint.setForeground(Color.GRAY);
            favoritePanel.add(hint);
        }
        for (String name : favorites) {
            JButton button = new JButton("★ " + name);
            button.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    quickSelect(name);
                }
            });
            favoritePanel.add(button);
        }
        favoritePanel.revalidate();
        favoritePanel.repaint();
    }

    /**
     * 즐겨찾기 버튼을 눌렀을 때 : 품목을 고르고, 가장 최근 구매의 금액과 참여자를 미리 채운다.
     * (구매자와 구매일은 그대로 — 사용자가 확인 후 [구매 기록 추가]를 눌러야 저장됨)
     */
    private void quickSelect(String itemName) {
        showItem(itemName);
        Purchase last = data.getLastPurchaseOf(itemName);
        if (last == null) {
            return;
        }
        costField.setText(String.valueOf(last.getCost()));
        List<String> sharers = last.getParticipantsAmong(data.getMembers());
        for (Map.Entry<String, JCheckBox> entry : participantBoxes.entrySet()) {
            entry.getValue().setSelected(sharers.contains(entry.getKey()));
        }
    }

    /**
     * 룸메이트 목록에 맞춰 참여자 체크박스를 다시 만든다.
     * @param selectAll true면 모두 체크, false면 기존 체크 상태 유지 (새로 등록된 룸메이트는 체크)
     */
    private void refreshParticipantBoxes(boolean selectAll) {
        Map<String, JCheckBox> old = participantBoxes;
        participantBoxes = new LinkedHashMap<>();
        participantBoxPanel.removeAll();
        for (String m : data.getMembers()) {
            boolean checked = selectAll || !old.containsKey(m) || old.get(m).isSelected();
            JCheckBox box = new JCheckBox(m, checked);
            participantBoxes.put(m, box);
            participantBoxPanel.add(box);
        }
        participantBoxPanel.revalidate();
        participantBoxPanel.repaint();
    }

    /** 표에 보여 줄 참여자 : 전원이면 "전원", 아니면 이름을 · 로 연결 */
    static String participantsText(Purchase p, List<String> members) {
        List<String> sharers = p.getParticipantsAmong(members);
        if (p.isForAll() || sharers.size() == members.size()) {
            return "전원";
        }
        return String.join("·", sharers);
    }

    /** 표를 다시 채운다. "정산 완료 기록도 보기"를 끄면 미정산 기록만 표시한다. (삭제 모드의 체크는 유지) */
    private void refreshTable() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        List<Purchase> checked = getCheckedPurchases();
        boolean showSettled = showSettledBox.isSelected();

        tableModel.setRowCount(0);
        rowPurchases = new ArrayList<>();
        int unsettledCount = 0;
        int settledCount = 0;
        for (Purchase p : data.getPurchasesSortedByDate()) {
            if (p.isSettled()) {
                settledCount++;
                if (!showSettled) {
                    continue; // 정산 완료 기록은 숨김 (DB에는 그대로 보관)
                }
            } else {
                unsettledCount++;
            }
            rowPurchases.add(p);
            String settled = p.isSettled() ? p.getSettledDate() + " 정산" : "미정산";
            tableModel.addRow(new Object[]{checked.contains(p), p.getDate().toString(), p.getItemName(), p.getBuyer(),
                    p.getCost(), participantsText(p, data.getMembers()), settled});
        }

        String text = "미정산 " + unsettledCount + "건";
        if (settledCount > 0) {
            text += showSettled ? " · 정산 완료 " + settledCount + "건 (회색)" : " · 정산 완료 " + settledCount + "건 숨김";
        }
        recordCountLabel.setText(text);
        updateSelectionBar();
    }
}
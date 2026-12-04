package app;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import logic.SettlementEngine;
import model.Purchase;

/**
 * [정산] 탭 — 물품별 선택 정산.
 * - 위 : 아직 정산되지 않은 구매 기록 목록 (체크박스로 정산할 기록 선택, 기본 전체 선택)
 * - 아래 : 선택한 기록만으로 계산한 개인별 지출 현황과 최소 송금 결과 (체크를 바꿀 때마다 바로 다시 계산)
 * 송금을 마친 뒤 [선택한 N건 정산 완료 처리]를 누르면 선택한 기록만 정산 완료로 표시되고,
 * 선택하지 않은 기록은 다음 정산에 남는다.
 * [지난 정산 회차]를 누르면 지금까지의 정산을 정산일별로 묶은 회차 목록(건수, 총액)을 볼 수 있다.
 */
public class SettlementPanel extends JPanel implements Refreshable {

    private static final int CHECK_COLUMN = 0;

    private AppData data;
    private Runnable onDataChanged;

    private DefaultTableModel tableModel;
    private JTable table;
    private List<Purchase> rowPurchases = new ArrayList<>(); // 표의 각 행에 해당하는 미정산 기록

    private JLabel selectionLabel = new JLabel(" ");
    private JLabel infoLabel = new JLabel(" ");
    private JTextArea paidArea = new JTextArea();
    private JTextArea transactionArea = new JTextArea();
    private JButton completeButton = new JButton("정산 완료 처리");

    public SettlementPanel(AppData data, Runnable onDataChanged) {
        this.data = data;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel center = new JPanel(new GridLayout(2, 1, 0, 8));
        center.add(createSelectionPanel());
        center.add(createResultPanel());

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT));
        completeButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                completeSettlement();
            }
        });
        JButton roundsButton = new JButton("지난 정산 회차");
        roundsButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showSettlementRounds();
            }
        });
        bottom.add(completeButton);
        bottom.add(roundsButton);
        bottom.add(infoLabel);

        add(center, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    /** 정산할 기록을 고르는 표 */
    private JPanel createSelectionPanel() {
        String[] columns = {"정산", "구매일", "품목", "구매자", "금액(원)", "참여자"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == CHECK_COLUMN; // 체크박스만 바꿀 수 있음
            }

            @Override
            public Class<?> getColumnClass(int column) {
                if (column == CHECK_COLUMN) {
                    return Boolean.class;
                }
                return column == 4 ? Integer.class : String.class;
            }
        };
        tableModel.addTableModelListener(e -> settle()); // 체크를 바꿀 때마다 바로 다시 계산

        table = new JTable(tableModel);
        table.setRowSelectionAllowed(false);
        table.getColumnModel().getColumn(CHECK_COLUMN).setMaxWidth(45);
        table.setDefaultRenderer(Integer.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.RIGHT);
                setText(String.format("%,d", (Integer) value)); // 금액 쉼표
                return this;
            }
        });

        JButton selectAllButton = new JButton("전체 선택");
        selectAllButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setAllChecked(true);
            }
        });
        JButton clearButton = new JButton("전체 해제");
        clearButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setAllChecked(false);
            }
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttons.add(selectAllButton);
        buttons.add(clearButton);
        buttons.add(selectionLabel);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("정산할 기록 선택 (미정산 기록)"));
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    /** 선택한 기록으로 계산한 결과 */
    private JPanel createResultPanel() {
        paidArea.setEditable(false);
        transactionArea.setEditable(false);

        JScrollPane paidScroll = new JScrollPane(paidArea);
        paidScroll.setBorder(BorderFactory.createTitledBorder("개인별 지출 현황 (선택한 기록 기준)"));
        JScrollPane transactionScroll = new JScrollPane(transactionArea);
        transactionScroll.setBorder(BorderFactory.createTitledBorder("최소 송금 정산 결과"));

        JPanel panel = new JPanel(new GridLayout(1, 2, 8, 0));
        panel.add(paidScroll);
        panel.add(transactionScroll);
        return panel;
    }

    private void setAllChecked(boolean checked) {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        for (int row = 0; row < tableModel.getRowCount(); row++) {
            tableModel.setValueAt(checked, row, CHECK_COLUMN);
        }
    }

    /** 체크한 기록 목록 */
    private List<Purchase> getCheckedPurchases() {
        List<Purchase> result = new ArrayList<>();
        for (int row = 0; row < tableModel.getRowCount(); row++) {
            if (Boolean.TRUE.equals(tableModel.getValueAt(row, CHECK_COLUMN))) {
                result.add(rowPurchases.get(row));
            }
        }
        return result;
    }

    /** 선택한 기록만으로 개인별 지출 현황과 송금 결과를 계산해 보여 준다. */
    private void settle() {
        paidArea.setText("");
        transactionArea.setText("");
        completeButton.setEnabled(false);

        List<String> members = data.getMembers();
        List<Purchase> selected = getCheckedPurchases();
        selectionLabel.setText("   선택 " + selected.size() + "건 / " + String.format("%,d", total(selected)) + "원");
        completeButton.setText("선택한 " + selected.size() + "건 정산 완료 처리");

        if (members.size() < 2) {
            paidArea.setText("정산하려면 룸메이트가 2명 이상 등록되어 있어야 합니다.");
            return;
        }
        if (rowPurchases.isEmpty()) {
            paidArea.setText("정산할 구매 기록이 없습니다. (모든 기록이 정산 완료 상태입니다)");
            return;
        }
        if (selected.isEmpty()) {
            paidArea.setText("위 목록에서 정산할 기록을 선택하세요.");
            return;
        }

        Map<String, Integer> paid = SettlementEngine.calculatePaid(selected, members);
        Map<String, Integer> shouldPay = SettlementEngine.calculateShouldPay(selected, members);

        StringBuilder sb = new StringBuilder();
        for (String m : members) {
            sb.append(m).append(" : 낸 금액 ").append(String.format("%,d", paid.get(m)))
              .append("원 / 부담할 금액 ").append(String.format("%,d", shouldPay.get(m))).append("원\n");
        }
        sb.append("\n※ 부담할 금액 = 각 구매 금액을 그 구매의 참여자 수로 나눈 금액의 합");
        paidArea.setText(sb.toString());

        List<SettlementEngine.Transaction> transactions = SettlementEngine.settleMinCashFlow(selected, members);
        if (transactions.isEmpty()) {
            transactionArea.setText("보낼 금액이 없습니다. (각자 부담할 금액만큼 이미 낸 상태)");
        } else {
            StringBuilder tb = new StringBuilder("총 " + transactions.size() + "건\n\n");
            for (SettlementEngine.Transaction t : transactions) {
                tb.append(t.from).append(" → ").append(t.to).append(" : ")
                  .append(String.format("%,d", t.amount)).append("원\n");
            }
            tb.append("\n송금을 모두 마쳤다면 아래 [정산 완료 처리]를 눌러 주세요.");
            transactionArea.setText(tb.toString());
        }
        completeButton.setEnabled(true);
    }

    /** 선택한 기록만 정산 완료로 표시한다. 선택하지 않은 기록은 다음 정산에 남는다. */
    private void completeSettlement() {
        List<Purchase> selected = getCheckedPurchases();
        if (selected.isEmpty()) {
            return;
        }
        int remaining = rowPurchases.size() - selected.size();
        String message = "선택한 구매 기록 " + selected.size() + "건(총 " + String.format("%,d", total(selected))
                + "원)을 정산 완료로 처리할까요?\n\n위 송금이 모두 끝난 뒤에 눌러 주세요.";
        if (remaining > 0) {
            message += "\n선택하지 않은 " + remaining + "건은 다음 정산에 남습니다.";
        }
        int answer = JOptionPane.showConfirmDialog(this, message, "정산 완료 확인", JOptionPane.YES_NO_OPTION);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        int count = data.settle(selected, LocalDate.now());
        if (count < 0) {
            return; // DB 연결 문제로 처리하지 못함 (안내는 MainFrame에서 표시)
        }
        JOptionPane.showMessageDialog(this, count + "건을 정산 완료로 처리했습니다.");
        refresh();
        onDataChanged.run();
    }

    /** 지난 정산 회차 목록(정산일, 건수, 총액)을 작은 창으로 보여 준다. */
    private void showSettlementRounds() {
        List<AppData.SettlementRound> rounds = data.getSettlementRounds();
        if (rounds.isEmpty()) {
            JOptionPane.showMessageDialog(this, "아직 정산 완료 처리한 기록이 없습니다.", "지난 정산 회차",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JOptionPane.showMessageDialog(this, createRoundsPanel(rounds), "지난 정산 회차", JOptionPane.PLAIN_MESSAGE);
    }

    /** 회차 목록 표 + 안내 문구 */
    JPanel createRoundsPanel(List<AppData.SettlementRound> rounds) {
        DefaultTableModel model = new DefaultTableModel(new String[]{"회차", "정산일", "건수", "총액(원)"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        for (AppData.SettlementRound r : rounds) {
            model.addRow(new Object[]{r.number + "회차", r.date.toString(), r.count + "건",
                    String.format("%,d", r.total)});
        }
        JTable roundTable = new JTable(model);
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        roundTable.getColumnModel().getColumn(2).setCellRenderer(right);
        roundTable.getColumnModel().getColumn(3).setCellRenderer(right);

        JScrollPane scroll = new JScrollPane(roundTable);
        scroll.setPreferredSize(new java.awt.Dimension(380, Math.min(200, 30 + rounds.size() * 18)));

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(new JLabel("<html>회차별 기록은 [구매 기록] 탭에서 <b>정산 완료 기록도 보기</b>를 체크하면<br>"
                + "확인할 수 있습니다. (정산 열을 누르면 회차별로 모입니다)</html>"), BorderLayout.SOUTH);
        return panel;
    }

    private int total(List<Purchase> purchases) {
        int sum = 0;
        for (Purchase p : purchases) {
            sum += p.getCost();
        }
        return sum;
    }

    /** 미정산 기록 목록을 다시 불러오고 모두 선택된 상태로 계산한다. */
    @Override
    public void refresh() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        rowPurchases = data.getUnsettledPurchasesSortedByDate();
        tableModel.setRowCount(0);
        for (Purchase p : rowPurchases) {
            tableModel.addRow(new Object[]{Boolean.TRUE, p.getDate().toString(), p.getItemName(), p.getBuyer(),
                    p.getCost(), PurchasePanel.participantsText(p, data.getMembers())});
        }
        LocalDate last = data.getLastSettledDate();
        infoLabel.setText("   마지막 정산일 : " + (last == null ? "없음" : last.toString()));
        settle();
    }
}
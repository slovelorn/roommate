package model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 한 번의 구매 기록을 나타내는 클래스.
 * 어떤 품목을, 누가, 얼마에, 언제 샀는지와 그 물품을 함께 쓰는 사람(참여자), 정산 완료 여부를 저장한다.
 */
public class Purchase {

    private String itemName;
    private String buyer;
    private int cost;
    private LocalDate date;
    private List<String> participants; // 이 구매 금액을 나눠 낼 사람들 (비어 있으면 룸메이트 전원)
    private LocalDate settledDate;     // 정산 완료일 (null이면 아직 정산되지 않은 기록)

    /** 새 구매 기록 (참여자 = 전원, 아직 정산되지 않은 상태) */
    public Purchase(String itemName, String buyer, int cost, LocalDate date) {
        this(itemName, buyer, cost, date, new ArrayList<>(), null);
    }

    /** 참여자를 지정한 새 구매 기록 */
    public Purchase(String itemName, String buyer, int cost, LocalDate date, List<String> participants) {
        this(itemName, buyer, cost, date, participants, null);
    }

    /** 참여자 정보 없이 정산일만 있는 기록 (참여자 = 전원) */
    public Purchase(String itemName, String buyer, int cost, LocalDate date, LocalDate settledDate) {
        this(itemName, buyer, cost, date, new ArrayList<>(), settledDate);
    }

    /** DB에서 불러올 때 사용 (참여자, 정산일 포함) */
    public Purchase(String itemName, String buyer, int cost, LocalDate date,
                    List<String> participants, LocalDate settledDate) {
        this.itemName = itemName;
        this.buyer = buyer;
        this.cost = cost;
        this.date = date;
        this.participants = new ArrayList<>(participants);
        this.settledDate = settledDate;
    }

    public String getItemName() {
        return itemName;
    }

    public String getBuyer() {
        return buyer;
    }

    public int getCost() {
        return cost;
    }

    public LocalDate getDate() {
        return date;
    }

    /** 참여자 목록 (비어 있으면 룸메이트 전원이 참여) */
    public List<String> getParticipants() {
        return Collections.unmodifiableList(participants);
    }

    /** 참여자를 따로 지정하지 않은 기록인지 (= 전원 참여) */
    public boolean isForAll() {
        return participants.isEmpty();
    }

    /**
     * 실제로 금액을 나눠 낼 사람들을 룸메이트 등록 순서대로 반환한다.
     * 참여자를 지정하지 않았거나, 지정한 사람이 모두 룸메이트 목록에 없으면 전원으로 본다.
     */
    public List<String> getParticipantsAmong(List<String> members) {
        List<String> result = new ArrayList<>();
        for (String m : members) {
            if (participants.contains(m)) {
                result.add(m);
            }
        }
        return result.isEmpty() ? new ArrayList<>(members) : result;
    }

    /** 참여자에 해당 이름이 직접 들어 있는지 ("전원" 기록은 false) */
    public boolean hasParticipant(String name) {
        return participants.contains(name);
    }

    public LocalDate getSettledDate() {
        return settledDate;
    }

    public boolean isSettled() {
        return settledDate != null;
    }

    /** 정산 완료로 표시한다. 이후 정산 금액 계산에서 제외된다. */
    public void markSettled(LocalDate settledDate) {
        this.settledDate = settledDate;
    }

    @Override
    public String toString() {
        return date + " | " + itemName + " | " + buyer + " | " + cost + "원"
                + " | " + (isForAll() ? "전원" : String.join("·", participants))
                + (isSettled() ? " | 정산 완료(" + settledDate + ")" : " | 미정산");
    }
}
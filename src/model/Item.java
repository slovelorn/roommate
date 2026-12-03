package model;

import java.util.List;

/**
 * 공동으로 사용하는 생필품 품목을 나타내는 클래스.
 * 품목 이름과 카테고리, 즐겨찾기 여부를 저장한다.
 * 실제 구매 이력은 Purchase 리스트에서 품목명으로 조회한다.
 */
public class Item {

    /** 선택할 수 있는 카테고리 목록 (카테고리를 정하지 않은 예전 품목은 "기타") */
    public static final List<String> CATEGORIES = List.of("생필품", "욕실", "주방", "세탁", "식품·간식", "기타");
    public static final String DEFAULT_CATEGORY = "기타";

    private String name;
    private String category;
    private boolean favorite;   // 즐겨찾기 (구매 입력 화면에 빠른 선택 버튼으로 표시)

    public Item(String name) {
        this(name, DEFAULT_CATEGORY, false);
    }

    public Item(String name, String category, boolean favorite) {
        this.name = name;
        setCategory(category);
        this.favorite = favorite;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    /** 목록에 없는 값이나 빈 값은 "기타"로 저장한다. */
    public void setCategory(String category) {
        this.category = (category != null && CATEGORIES.contains(category)) ? category : DEFAULT_CATEGORY;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    @Override
    public String toString() {
        return name;
    }
}
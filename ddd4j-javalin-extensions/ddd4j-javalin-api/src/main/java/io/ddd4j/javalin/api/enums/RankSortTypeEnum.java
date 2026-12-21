package io.ddd4j.javalin.api.enums;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 同分排序规则枚举类
 */
public enum RankSortTypeEnum {

    /**
     * 同分并列占名次: 1
     * 示例：90, 90, 90, 80, 80, 70, 60, 60, 50, 40
     * 则排名为：1, 1, 1, 4, 4, 6, 6, 6, 9, 10
     */
    SAME_NON_CONTINUOUS("同分并列占名次", 1),

    /**
     * 同分并列不占名次: 2
     * 示例：90, 90, 90, 80, 80, 70, 60, 60, 50, 40
     * 则排名为：1, 1, 1, 2, 2, 3, 4, 4, 5, 6
     */
    SAME_CONTINUOUS("同分并列不占名次", 2),

    /**
     * 同分非并列（可能存在同分两次排名不一样）: 3
     * 示例：90, 90, 90, 80, 80, 70, 60, 60, 50, 40
     * 则排名为：1, 2, 3, 4, 5, 6, 7, 8, 9, 10
     */
    NATURAL("同分非并列", 3);

    private static final RankSortTypeEnum DEFAULT_SORT_TYPE = RankSortTypeEnum.SAME_CONTINUOUS;

    private final String name;

    private final Integer value;

    /**
     * 返回排名规则名称。
     * @return 排名规则名称
     */
    public String getName() {
        return name;
    }

    /**
     * 返回排名规则对应的数值。
     * @return 排名规则对应的数值
     */
    public Integer getValue() {
        return value;
    }

    RankSortTypeEnum(String name, Integer value) {
        this.name = name;
        this.value = value;
    }

    /**
     * 判断是否表示同一类型。
     * @param sortType 待比较的排名规则
     * @return 是否表示同一类型
     */
    public boolean equals(RankSortTypeEnum sortType) {
        if (Objects.isNull(sortType)) {
            return Boolean.FALSE;
        }
        return this.compareTo(sortType) == 0;
    }

    @Override
    public String toString() {
        return name + " -> " + value;
    }

    /**
     * 返回名称对应的排名类型值，未找到时为空。
     * @param name 名称
     * @return 名称对应的排名类型值，未找到时为空
     */
    public static Integer getValueByName(String name) {
        Map<String, Integer> map = Arrays.stream(RankSortTypeEnum.values()).collect(Collectors.toMap(RankSortTypeEnum::getName, RankSortTypeEnum::getValue));
        return map.get(name);
    }

    /**
     * 返回类型值对应的名称，未找到时为空。
     * @param value 关联值
     * @return 类型值对应的名称，未找到时为空
     */
    public static String getNameByValue(Integer value) {
        Map<Integer, String> map = Arrays.stream(RankSortTypeEnum.values()).collect(Collectors.toMap(RankSortTypeEnum::getValue, RankSortTypeEnum::getName));
        return map.get(value);
    }

    /**
     * 返回类型值对应的枚举，未找到时返回默认排序类型。
     * @param value 关联值
     * @return 类型值对应的枚举，未找到时返回默认排序类型
     */
    public static RankSortTypeEnum getEnumByValue(Integer value) {
        for (RankSortTypeEnum loop : RankSortTypeEnum.values()) {
            if (loop.getValue().equals(value)) {
                return loop;
            }
        }
        return DEFAULT_SORT_TYPE;
    }

}

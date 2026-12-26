package com.herb.memorize;

import java.util.ArrayList;
import java.util.List;

/** 导入的背诵文档：按「段落」保存，每段带页码（PDF/EPUB/分页符） */
public class Doc {

    public String id = "d" + System.currentTimeMillis();
    public String name = "";
    public long created = System.currentTimeMillis();
    public int count = 0;   // 列表页用：段落数
    public final List<String> text = new ArrayList<>();
    public final List<Integer> page = new ArrayList<>();

    public int size() { return text.size(); }

    public int maxPage() {
        int m = 1;
        for (int p : page) if (p > m) m = p;
        return m;
    }
}

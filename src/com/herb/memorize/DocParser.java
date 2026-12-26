package com.herb.memorize;

import android.content.Context;
import android.net.Uri;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 任意文档 → 分段文本（每段带页码，供「选段 / 选页 / 整篇」配音）。
 * 支持：txt / md / docx / pdf / epub；其余按 UTF-8 纯文本尝试。
 */
public class DocParser {

    public static class Result {
        public Doc doc;
        public String error;
    }

    public static Result parse(Context ctx, Uri uri, String displayName) {
        Result r = new Result();
        try {
            String name = displayName == null ? "" : displayName;
            String lower = name.toLowerCase();
            File tmp = new File(ctx.getCacheDir(), "import_tmp_" + System.currentTimeMillis());
            try (InputStream in = ctx.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(tmp)) {
                if (in == null) { r.error = "无法打开所选文件"; return r; }
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }

            Doc d = new Doc();
            d.name = name.length() == 0 ? "未命名文档" : name;

            if (lower.endsWith(".pdf")) {
                parsePdf(tmp, d);
            } else if (lower.endsWith(".docx")) {
                parseDocx(tmp, d);
            } else if (lower.endsWith(".epub")) {
                parseEpub(tmp, d);
            } else if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".text")) {
                parseTxt(tmp, d);
            } else {
                // 未知扩展名：先当 zip 里的 docx/epub 试，再当纯文本
                if (!tryZip(tmp, d)) parseTxt(tmp, d);
            }
            tmp.delete();

            if (d.text.isEmpty()) {
                r.error = "没有从文档里提取到文字（可能是扫描版图片 PDF 或加密文件）";
                return r;
            }
            r.doc = d;
            return r;
        } catch (Throwable e) {
            r.error = "解析失败：" + e.getMessage();
            return r;
        }
    }

    // ---------- 纯文本 / Markdown ----------

    private static void parseTxt(File f, Doc d) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        String content = sb.toString();
        if (content.indexOf('\uFFFD') >= 0) {
            // 非 UTF-8：退回 GBK
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    new FileInputStream(f), "GBK"))) {
                StringBuilder g = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) g.append(line).append('\n');
                content = g.toString();
            } catch (Exception ignored) {}
        }
        content = content.replace("\r\n", "\n").replace('\r', '\n').replace("\uFEFF", "");
        int page = 1;
        String[] rawParas = content.split("\n\\s*\n");
        for (String p : rawParas) {
            String t = p.replaceAll("[ \\t]+", " ").trim();
            if (t.length() == 0) continue;
            // 表单换页符单独算页
            String[] pages = t.split("\f");
            for (int i = 0; i < pages.length; i++) {
                String seg = pages[i].trim();
                if (seg.length() == 0) continue;
                if (seg.length() > 600) {
                    for (String ch : splitLong(seg, 400)) add(d, ch, page);
                } else {
                    add(d, seg, page);
                }
                if (i < pages.length - 1) page++;
            }
        }
    }

    // ---------- DOCX ----------

    private static void parseDocx(File f, Doc d) throws Exception {
        ZipFile z = new ZipFile(f);
        ZipEntry e = z.getEntry("word/document.xml");
        if (e == null) { z.close(); throw new Exception("不是有效的 docx 文件"); }
        String xml = readEntry(z, e);
        z.close();
        // 段落按 </w:p> 切，段落内只取 <w:t> 文本
        String[] paras = xml.split("</w:p>");
        int page = 1;
        StringBuilder cur = new StringBuilder();
        for (String para : paras) {
            StringBuilder p = new StringBuilder();
            int pos = 0;
            while (true) {
                int s = para.indexOf("<w:t", pos);
                if (s < 0) break;
                int gt = para.indexOf('>', s);
                if (gt < 0) break;
                int end = para.indexOf("</w:t>", gt);
                if (end < 0) break;
                p.append(unescapeXml(para.substring(gt + 1, end)));
                pos = end + 6;
            }
            String t = p.toString().replaceAll("[ \\t]+", " ").trim();
            if (t.length() == 0) continue;
            if (t.length() > 600) {
                for (String ch : splitLong(t, 400)) add(d, ch, page);
            } else {
                add(d, t, page);
            }
            if (cur.length() > 0) cur.setLength(0);
        }
    }

    // ---------- EPUB ----------

    private static void parseEpub(File f, Doc d) throws Exception {
        ZipFile z = new ZipFile(f);
        int page = 1;
        Enumeration<? extends ZipEntry> en = z.entries();
        List<ZipEntry> htmls = new ArrayList<>();
        while (en.hasMoreElements()) {
            ZipEntry e2 = en.nextElement();
            String n = e2.getName().toLowerCase();
            if (e2.isDirectory()) continue;
            if (n.endsWith(".xhtml") || n.endsWith(".html") || n.endsWith(".htm")) htmls.add(e2);
        }
        htmls.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (ZipEntry e : htmls) {
            String html = readEntry(z, e).replaceAll("(?is)<script.*?</script>", " ")
                    .replaceAll("(?is)<style.*?</style>", " ");
            String[] blocks = html.split("(?i)</?(?:p|div|h[1-6]|li|tr|br|section)[^>]*>");
            for (String b : blocks) {
                String t = stripTags(b).replaceAll("[ \\t]+", " ").trim();
                if (t.length() == 0) continue;
                if (t.length() > 600) {
                    for (String ch : splitLong(t, 400)) add(d, ch, page);
                } else {
                    add(d, t, page);
                }
            }
            page++;
        }
        z.close();
    }

    // ---------- PDF ----------

    private static void parsePdf(File f, Doc d) throws Throwable {
        try {
            Class<?> loader = Class.forName("com.tom_roush.pdfbox.android.PDFBoxResourceLoader");
            // init 需要 context；若未初始化这里跳过（调用方已 init）
        } catch (ClassNotFoundException e) {
            throw new Exception("当前版本不支持 PDF（缺少 PDFBox）");
        }
        parsePdfWithBox(f, d);
    }

    private static void parsePdfWithBox(File f, Doc d) throws Exception {
        com.tom_roush.pdfbox.pdmodel.PDDocument pdf =
                com.tom_roush.pdfbox.pdmodel.PDDocument.load(f);
        try {
            com.tom_roush.pdfbox.text.PDFTextStripper stripper =
                    new com.tom_roush.pdfbox.text.PDFTextStripper();
            int pages = pdf.getNumberOfPages();
            for (int i = 1; i <= pages; i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                String txt;
                try { txt = stripper.getText(pdf); } catch (Exception e) { txt = ""; }
                txt = txt.replace("\r\n", "\n").replace('\r', '\n');
                for (String p : txt.split("\n\\s*\n")) {
                    String t = p.replaceAll("[ \\t]+", " ").trim();
                    if (t.length() == 0) continue;
                    if (t.length() > 600) {
                        for (String ch : splitLong(t, 400)) add(d, ch, i);
                    } else {
                        add(d, t, i);
                    }
                }
            }
        } finally {
            try { pdf.close(); } catch (Exception ignored) {}
        }
    }

    // ---------- 工具 ----------

    private static void add(Doc d, String text, int page) {
        d.text.add(text);
        d.page.add(Math.max(1, page));
    }

    private static List<String> splitLong(String s, int max) {
        List<String> out = new ArrayList<>();
        int start = 0;
        while (start < s.length()) {
            int end = Math.min(s.length(), start + max);
            // 尽量在标点处断
            if (end < s.length()) {
                int cut = -1;
                for (int i = end; i > Math.max(start + max / 2, start); i--) {
                    char c = s.charAt(i - 1);
                    if ("。！？；.!?;\n".indexOf(c) >= 0) { cut = i; break; }
                }
                if (cut > 0) end = cut;
            }
            String part = s.substring(start, end).trim();
            if (part.length() > 0) out.add(part);
            start = end;
        }
        return out;
    }

    private static String readEntry(ZipFile z, ZipEntry e) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                z.getInputStream(e), StandardCharsets.UTF_8))) {
            String l;
            while ((l = br.readLine()) != null) sb.append(l).append('\n');
        }
        return sb.toString();
    }

    private static boolean tryZip(File f, Doc d) {
        try {
            ZipFile z = new ZipFile(f);
            boolean ok = z.getEntry("word/document.xml") != null;
            z.close();
            if (ok) { parseDocx(f, d); return true; }
            ZipFile z2 = new ZipFile(f);
            boolean epub = z2.getEntry("META-INF/container.xml") != null;
            z2.close();
            if (epub) { parseEpub(f, d); return true; }
        } catch (Exception ignored) {}
        return false;
    }

    private static String stripTags(String html) {
        String s = html.replaceAll("(?s)<[^>]*>", " ");
        return unescapeXml(s);
    }

    private static String unescapeXml(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
                .replace("&quot;", "\"").replace("&apos;", "'")
                .replace("&#160;", " ").replace("&nbsp;", " ");
    }
}

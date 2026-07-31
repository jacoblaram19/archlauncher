package com.jlr.archlauncher;

/** Türkçe/aksanlı harfleri ASCII karşılığına indirger; hem sıralama hem arama için. */
public final class Text {
    private Text() {}

    private static final String FROM = "çğıİöşüÇĞÖŞÜâîûÂÎÛéèêëÉÈÊËáàäÁÀÄíìïÍÌÏóòôÓÒÔúùÚÙñÑ";
    private static final String TO   = "cgiIosuCGOSUaiuAIUeeeeEEEEaaaAAAiiiIIIoooOOOuuUUnN";

    public static String foldToAscii(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int idx = FROM.indexOf(c);
            sb.append(idx >= 0 ? TO.charAt(idx) : c);
        }
        return sb.toString();
    }
}

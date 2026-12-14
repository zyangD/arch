package com.arch.nancheng.service.impl;

import java.util.*;

/** 兽骨鉴定表 122 列表头定义（key=Excel列字母，label=表头文字）。
 *  列顺序与附件 T6360-1H398兽骨鉴定.xlsx 完全一致，导入/导出/前端渲染共用。 */
public final class BoneAppraisalHeaders {
    public static final class Header {
        public final String key; public final String label;
        Header(String k, String l) { this.key=k; this.label=l; }
    }
    private static final List<Header> LIST = new ArrayList<Header>();
    static {
        LIST.add(hdr("A", "遗址"));
        LIST.add(hdr("B", "探方"));
        LIST.add(hdr("C", "单位"));
        LIST.add(hdr("D", "年代"));
        LIST.add(hdr("E", "种属"));
        LIST.add(hdr("F", "骨骼名称"));
        LIST.add(hdr("G", "部位"));
        LIST.add(hdr("H", "左右"));
        LIST.add(hdr("I", "数量"));
        LIST.add(hdr("J", "保存状况1"));
        LIST.add(hdr("K", "体积保存"));
        LIST.add(hdr("L", "保存状况2"));
        LIST.add(hdr("M", "骺面保存情况"));
        LIST.add(hdr("N", "愈合"));
        LIST.add(hdr("O", "痕迹"));
        LIST.add(hdr("P", "性别"));
        LIST.add(hdr("Q", "幼年与否"));
        LIST.add(hdr("R", "备注"));
        LIST.add(hdr("S", "重量（g）"));
        LIST.add(hdr("T", "牙齿保存"));
        LIST.add(hdr("U", "dP4磨蚀"));
        LIST.add(hdr("V", "P4磨蚀"));
        LIST.add(hdr("W", "M1长"));
        LIST.add(hdr("X", "M1前宽（宽）"));
        LIST.add(hdr("Y", "M1后宽"));
        LIST.add(hdr("Z", "M1磨蚀"));
        LIST.add(hdr("AA", "M2长"));
        LIST.add(hdr("AB", "M2前宽（宽）"));
        LIST.add(hdr("AC", "M2后宽"));
        LIST.add(hdr("AD", "M2磨蚀"));
        LIST.add(hdr("AE", "M3长"));
        LIST.add(hdr("AF", "M3宽"));
        LIST.add(hdr("AG", "M3磨蚀"));
        LIST.add(hdr("AH", "GLP"));
        LIST.add(hdr("AI", "LG"));
        LIST.add(hdr("AJ", "BG"));
        LIST.add(hdr("AK", "SLC"));
        LIST.add(hdr("AL", "GL（总长）"));
        LIST.add(hdr("AM", "GLpe"));
        LIST.add(hdr("AN", "GB"));
        LIST.add(hdr("AO", "GH"));
        LIST.add(hdr("AP", "BFcr"));
        LIST.add(hdr("AQ", "BFcd"));
        LIST.add(hdr("AR", "Bp（近端长）"));
        LIST.add(hdr("AS", "BFp"));
        LIST.add(hdr("AT", "BT"));
        LIST.add(hdr("AU", "Dp（近端宽）"));
        LIST.add(hdr("AV", "DPA"));
        LIST.add(hdr("AW", "SC"));
        LIST.add(hdr("AX", "SD"));
        LIST.add(hdr("AY", "SDO"));
        LIST.add(hdr("AZ", "LO"));
        LIST.add(hdr("BA", "Bd（远端长）"));
        LIST.add(hdr("BB", "BFd"));
        LIST.add(hdr("BC", "Dd（远端宽）"));
        LIST.add(hdr("BD", "DD"));
        LIST.add(hdr("BE", "LA"));
        LIST.add(hdr("BF", "LAR"));
        LIST.add(hdr("BG", "BPC"));
        LIST.add(hdr("BH", "DC"));
        LIST.add(hdr("BI", "角环近端周长"));
        LIST.add(hdr("BJ", "角环前后"));
        LIST.add(hdr("BK", "角环左右"));
        LIST.add(hdr("BL", "BFd"));
        LIST.add(hdr("BM", "LmT"));
        LIST.add(hdr("BN", "H"));
        LIST.add(hdr("BO", "枕骨鳞部最小宽"));
        LIST.add(hdr("BP", "1"));
        LIST.add(hdr("BQ", "2"));
        LIST.add(hdr("BR", "3"));
        LIST.add(hdr("BS", "4"));
        LIST.add(hdr("BT", "5"));
        LIST.add(hdr("BU", "5a"));
        LIST.add(hdr("BV", "6"));
        LIST.add(hdr("BW", "7"));
        LIST.add(hdr("BX", "8"));
        LIST.add(hdr("BY", "9"));
        LIST.add(hdr("BZ", "9a"));
        LIST.add(hdr("CA", "10"));
        LIST.add(hdr("CB", "11"));
        LIST.add(hdr("CC", "12"));
        LIST.add(hdr("CD", "13"));
        LIST.add(hdr("CE", "13a"));
        LIST.add(hdr("CF", "14"));
        LIST.add(hdr("CG", "15"));
        LIST.add(hdr("CH", "16b"));
        LIST.add(hdr("CI", "16c"));
        LIST.add(hdr("CJ", "17"));
        LIST.add(hdr("CK", "18"));
        LIST.add(hdr("CL", "19"));
        LIST.add(hdr("CM", "20"));
        LIST.add(hdr("CN", "18a"));
        LIST.add(hdr("CO", "20（L)"));
        LIST.add(hdr("CP", "20（B)"));
        LIST.add(hdr("CQ", "21（L)"));
        LIST.add(hdr("CR", "21（B)"));
        LIST.add(hdr("CS", "22"));
        LIST.add(hdr("CT", "22c"));
        LIST.add(hdr("CU", "23"));
        LIST.add(hdr("CV", "24"));
        LIST.add(hdr("CW", "25"));
        LIST.add(hdr("CX", "26"));
        LIST.add(hdr("CY", "27"));
        LIST.add(hdr("CZ", "28"));
        LIST.add(hdr("DA", "29"));
        LIST.add(hdr("DB", "40"));
        LIST.add(hdr("DC", "44"));
        LIST.add(hdr("DD", "DLS"));
        LIST.add(hdr("DE", "Ld"));
        LIST.add(hdr("DF", "MBS"));
        LIST.add(hdr("DG", "GLI"));
        LIST.add(hdr("DH", "GLm"));
        LIST.add(hdr("DI", "DI"));
        LIST.add(hdr("DJ", "Dm"));
        LIST.add(hdr("DK", "GLP"));
        LIST.add(hdr("DL", "LG"));
        LIST.add(hdr("DM", "BG"));
        LIST.add(hdr("DN", "HF"));
        LIST.add(hdr("DO", "GLF"));
        LIST.add(hdr("DP", "SC"));
        LIST.add(hdr("DQ", "螺高"));
        LIST.add(hdr("DR", "螺宽"));
    }
    public static List<Header> all() { return Collections.unmodifiableList(LIST); }
    /** 供前端下发的 [{key,label}] */
    public static List<Map<String,String>> asMaps() {
        List<Map<String,String>> out = new ArrayList<Map<String,String>>();
        for (Header h : LIST) { Map<String,String> m=new HashMap<String,String>(); m.put("key",h.key); m.put("label",h.label); out.add(m); }
        return out;
    }
    private static Header hdr(String k, String l) { return new Header(k,l); }
    private BoneAppraisalHeaders() {}
}

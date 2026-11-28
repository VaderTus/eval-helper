package com.vadertus.evalhelper;

/** 1~14 节的起止时刻（教务没有这个接口，本地维护） */
public class Periods {

    public static final String[][] TIMES = {
            {"08:00", "08:40"},
            {"08:45", "09:25"},
            {"09:50", "10:30"},
            {"10:35", "11:15"},
            {"11:20", "12:00"},
            {"14:30", "15:10"},
            {"15:15", "15:55"},
            {"16:15", "16:55"},
            {"17:00", "17:40"},
            {"19:30", "20:10"},
            {"20:15", "20:55"},
            {"21:00", "21:40"},
            {"21:45", "22:25"},
            {"22:30", "23:10"},
    };

    public static String start(int s) {
        int i = s - 1;
        return (i >= 0 && i < TIMES.length) ? TIMES[i][0] : "";
    }

    public static String end(int s) {
        int i = s - 1;
        return (i >= 0 && i < TIMES.length) ? TIMES[i][1] : "";
    }
}

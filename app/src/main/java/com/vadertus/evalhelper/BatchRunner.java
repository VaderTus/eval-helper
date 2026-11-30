package com.vadertus.evalhelper;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 后台批量评课：读本地模板 → 匹配结构 → 提交。
 */
public class BatchRunner {

    public static String runPending(Context ctx) throws Exception {
        JSONArray templates;
        try {
            templates = new JSONArray(ctx.getSharedPreferences("eval_helper", Context.MODE_PRIVATE)
                    .getString("templates", "[]"));
        } catch (Exception e) {
            templates = new JSONArray();
        }

        JSONArray tasks = JwEngine.fetchTasks();
        int ok = 0, fail = 0, skip = 0, none = 0;

        for (int i = 0; i < tasks.length(); i++) {
            JSONObject t = tasks.getJSONObject(i);
            if (!"pending".equals(t.optString("status"))) continue;
            String sig = t.optString("sig");
            JSONArray answers = null;
            for (int k = 0; k < templates.length(); k++) {
                JSONObject tp = templates.optJSONObject(k);
                if (tp != null && sig.equals(tp.optString("sig"))) {
                    answers = tp.optJSONArray("answers");
                    break;
                }
            }
            if (answers == null) {
                none++;
                continue;
            }
            boolean done = JwEngine.submit(
                    t.optString("kcmc"), t.optString("kcrwdm"), t.optString("wjdm"),
                    t.optString("xnxqdm"), answers);
            if (done) ok++; else fail++;
            Thread.sleep(600);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("成功 ").append(ok).append(" 门");
        if (fail > 0) sb.append("，失败 ").append(fail).append(" 门");
        if (none > 0) sb.append("，缺模板 ").append(none).append(" 门");
        if (ok + fail + none == 0) sb.append("，今天没有可评的课");
        try {
            sb.append("；").append(JwEngine.runKtpjAuto(3));
        } catch (Exception e) { }
        return sb.toString();
    }
}


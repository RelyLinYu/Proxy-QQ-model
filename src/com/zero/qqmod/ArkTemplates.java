package com.zero.qqmod;

import android.content.Context;

/** Loads the offline template catalogue extracted from the referenced article. */
public final class ArkTemplates {
    public static org.json.JSONArray load(Context context) throws Throwable {
        Context module = context.createPackageContext("com.zero.qqmod",
                Context.CONTEXT_IGNORE_SECURITY);
        java.io.InputStream input = module.getAssets().open("ark/templates.json");
        try {
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) output.write(buffer, 0, read);
            org.json.JSONArray all = new org.json.JSONArray(new String(output.toByteArray(), "UTF-8"));
            try {
                org.json.JSONArray custom = new org.json.JSONArray(
                        Cfg.value("ark_custom_templates", "[]"));
                for (int i = 0; i < custom.length(); i++) all.put(custom.getJSONObject(i));
            } catch (Throwable ignored) { }
            return all;
        } finally {
            input.close();
        }
    }

    public static java.io.InputStream openImage(Context context, String name) throws Throwable {
        Context module = context.createPackageContext("com.zero.qqmod",
                Context.CONTEXT_IGNORE_SECURITY);
        return module.getAssets().open("ark/" + name);
    }

    private ArkTemplates() { }
}

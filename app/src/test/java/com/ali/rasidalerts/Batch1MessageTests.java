package com.ali.rasidalerts;

public final class Batch1MessageTests {
    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        AiSellerMessage.Facts heat = AiSellerMessage.parseFacts(json("[\"heat\"]"));
        check("defects non-empty parses", heat != null && heat.defects.contains("heat"));
        AiSellerMessage.Facts mixed = AiSellerMessage.parseFacts(json("[123,\"noise\",\"unknown\",\"noise\",null,true]"));
        check("defects mixed safe", mixed != null && mixed.defects.size() == 1 && mixed.defects.contains("noise"));
        StringBuilder many = new StringBuilder("[");
        for (int i = 0; i < 200; i++) many.append(i == 0 ? "\"scratch\"" : ",\"x\"");
        many.append(']');
        AiSellerMessage.Facts longList = AiSellerMessage.parseFacts(json(many.toString()));
        check("defects long safe", longList != null && longList.defects.contains("scratch"));
        check("defects missing safe", AiSellerMessage.parseFacts(json(null)) != null);
        check("defects empty safe", AiSellerMessage.parseFacts(json("[]")) != null);

        String[] notUnopened = {"شبه جديد", "كأنه جديد", "كانه جديد", "يد جديدة", "سماعة جديدة", "شريط جديد"};
        for (String text : notUnopened) {
            String msg = SellerMessage.build("سوني 5 سليم", text, 2);
            check("not unopened: " + text, msg.contains("مفتوح"));
        }
        String[] unopened = {"جديد بالكرتون", "ما انفتح", "جديد لم يستخدم", "يد جديدة والجهاز جديد بالكرتون"};
        for (String text : unopened) {
            String msg = SellerMessage.build("سوني 5 سليم", text, 2);
            check("unopened: " + text, !msg.contains("هل الجهاز مفتوح"));
        }

        check("UA version", "RasidAlerts/1.7.14 (Android; personal listing monitor)"
                .equals(UrlPolicy.asciiUserAgent("1.7.14")));
        check("UA fallback", UrlPolicy.asciiUserAgent("").startsWith("RasidAlerts/unknown"));
        check("UA arabic label stripped ascii", isAscii(UrlPolicy.asciiUserAgent("الإصدار 1.7.14")));
        check("UA null ascii", isAscii(UrlPolicy.asciiUserAgent(null)));

        System.out.println("Batch1MessageTests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) throw new AssertionError(failed + " failed");
    }

    private static String json(String defects) {
        String defectsPart = defects == null ? "" : "\"defects\":" + defects + ",";
        return "{\"category\":\"slim\",\"openedStatus\":\"unknown\",\"repairedStatus\":\"unknown\","
                + "\"accessoriesStatus\":\"unknown\",\"controllerStatus\":\"present\",\"boxStatus\":\"unknown\","
                + "\"cleanlinessStatus\":\"clean\",\"availabilityMentioned\":false," + defectsPart
                + "\"defectNote\":\"\",\"confidence\":0.9}";
    }

    private static boolean isAscii(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) > 127) return false;
        return true;
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++; else { failed++; System.out.println("FAIL " + name); }
    }
}

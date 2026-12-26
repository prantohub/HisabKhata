package com.hisabkhata.app.widgets;

import java.util.HashMap;
import java.util.Map;

/** Widget labels in English and Bangla. The language follows the app (sent with the figures). */
final class WidgetText {
    private WidgetText() {}

    private static final Map<String, String[]> T = new HashMap<>();
    private static void p(String k, String en, String bn) { T.put(k, new String[]{en, bn}); }
    static {
        p("t_balance", "Business Balance", "ব্যবসার ব্যালেন্স");
        p("t_flow", "Income & Expense", "আয় ও ব্যয়");
        p("t_due", "Due & Payable", "পাওনা ও দেনা");
        p("t_quick", "Quick Actions", "দ্রুত কাজ");
        p("t_month", "Monthly Report", "মাসিক রিপোর্ট");
        p("t_cb", "Cash & Bank", "নগদ ও ব্যাংক");
        p("total", "Total Balance", "মোট ব্যালেন্স");
        p("cash", "Cash", "নগদ");
        p("cashhand", "Cash in Hand", "হাতে নগদ");
        p("bank", "Bank", "ব্যাংক");
        p("mob", "Mobile Banking", "মোবাইল ব্যাংকিং");
        p("income", "Income", "আয়");
        p("expense", "Expense", "ব্যয়");
        p("net", "Net Cash Flow", "নিট নগদ প্রবাহ");
        p("today", "Today", "আজ");
        p("yday", "Yesterday", "গতকাল");
        p("week", "This Week", "এই সপ্তাহ");
        p("month", "This Month", "এই মাস");
        p("rec", "Receivable", "পাওনা");
        p("pay", "Payable", "দেনা");
        p("netdue", "Net", "নিট");
        p("parties", "%d parties", "%d জন");
        p("profit", "Net Profit", "নিট লাভ");
        p("loss", "Net Loss", "নিট ক্ষতি");
        p("vsprev", "%s vs last month", "গত মাসের তুলনায় %s");
        p("updated", "Updated %s", "আপডেট %s");
        p("empty", "Open Hisab Khata and sign in to show your figures.", "হিসাব দেখাতে Hisab Khata খুলে সাইন ইন করুন।");
        p("adminonly", "Only the admin can see these figures.", "এই হিসাব শুধু অ্যাডমিন দেখতে পারবেন।");
        p("noacc", "No cash or bank account yet.", "এখনো কোনো নগদ বা ব্যাংক অ্যাকাউন্ট নেই।");
        p("a_income", "Add Income", "আয় যোগ");
        p("a_expense", "Add Expense", "ব্যয় যোগ");
        p("a_receive", "Receive Payment", "টাকা গ্রহণ");
        p("a_give", "Give Payment", "টাকা প্রদান");
        p("a_sale", "New Sale", "নতুন বিক্রয়");
        p("a_purchase", "New Purchase", "নতুন ক্রয়");
        p("more", "+%d more", "+আরও %d");
    }

    static String get(String lang, String key) {
        String[] v = T.get(key);
        if (v == null) return key;
        return "bn".equals(lang) ? v[1] : v[0];
    }
}

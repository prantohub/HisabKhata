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
        p("party", "%d party", "%d জন");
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
        p("i_bar", "In/out bar", "জমা/খরচ বার");
        p("i_count", "Number of parties", "কতজন");
        p("i_compare", "Compare with last month", "গত মাসের সাথে তুলনা");
        p("i_chart", "6-month chart", "৬ মাসের চার্ট");
        p("m0", "This month", "এই মাস");
        p("m1", "Last month", "গত মাস");
        p("m2", "2 months ago", "২ মাস আগে");
        p("m3", "3 months ago", "৩ মাস আগে");
        p("m4", "4 months ago", "৪ মাস আগে");
        p("m5", "5 months ago", "৫ মাস আগে");
        p("noaction", "Choose shortcuts in the widget settings.", "উইজেট সেটিংসে শর্টকাট বাছুন।");
        p("s_title", "Customize widget", "উইজেট কাস্টমাইজ");
        p("s_list", "Home Screen Widgets", "হোম স্ক্রিন উইজেট");
        p("s_preview", "Preview", "প্রিভিউ");
        p("s_theme", "Theme", "থিম");
        p("o_system", "System", "সিস্টেম");
        p("o_light", "Light", "লাইট");
        p("o_dark", "Dark", "ডার্ক");
        p("s_bg", "Background", "ব্যাকগ্রাউন্ড");
        p("o_solid", "Solid", "সলিড");
        p("o_gradient", "Gradient", "গ্রেডিয়েন্ট");
        p("o_transparent", "Transparent", "স্বচ্ছ");
        p("s_accent", "Accent colour", "অ্যাকসেন্ট রং");
        p("o_red", "Red", "লাল");
        p("o_blue", "Blue", "নীল");
        p("o_green", "Green", "সবুজ");
        p("o_purple", "Purple", "বেগুনি");
        p("s_radius", "Corner radius", "কোণের গোলাই");
        p("s_text", "Text size", "লেখার সাইজ");
        p("o_small", "Small", "ছোট");
        p("o_medium", "Medium", "মাঝারি");
        p("o_large", "Large", "বড়");
        p("s_layout", "Layout", "লেআউট");
        p("o_compact", "Compact", "কমপ্যাক্ট");
        p("o_standard", "Standard", "স্ট্যান্ডার্ড");
        p("o_detailed", "Detailed", "বিস্তারিত");
        p("s_opacity", "Background opacity", "ব্যাকগ্রাউন্ডের ঘনত্ব");
        p("s_currency", "Currency format", "টাকার ফরম্যাট");
        p("s_decimals", "Show paisa (.00)", "পয়সা দেখান (.০০)");
        p("s_filter", "Date filter", "তারিখ ফিল্টার");
        p("s_items", "Show / hide information", "তথ্য দেখান / লুকান");
        p("s_accounts", "Accounts and order", "অ্যাকাউন্ট ও ক্রম");
        p("s_accounts_none", "Accounts appear here after the app sends its figures.", "অ্যাপ হিসাব পাঠানোর পর অ্যাকাউন্টগুলো এখানে দেখাবে।");
        p("s_privacy", "Privacy", "গোপনীয়তা");
        p("s_hideall", "Hide all balances on every widget", "সব উইজেটে সব ব্যালেন্স লুকান");
        p("s_hideall_sub", "While on, no widget shows amounts and the eye button is hidden.", "চালু থাকলে কোনো উইজেটে অঙ্ক দেখাবে না, চোখ বোতামও থাকবে না।");
        p("s_save", "Save", "সেভ করুন");
        p("s_saved", "Widget saved", "উইজেট সেভ হয়েছে");
        p("s_placed", "Widgets on your home screen", "হোম স্ক্রিনে থাকা উইজেট");
        p("s_none", "No Hisab Khata widget on the home screen yet.", "হোম স্ক্রিনে এখনো কোনো Hisab Khata উইজেট নেই।");
        p("s_add", "Add a widget", "উইজেট যোগ করুন");
        p("s_customize", "Customize", "কাস্টমাইজ");
        p("s_add_manual", "Long-press the home screen, tap Widgets and choose Hisab Khata.", "হোম স্ক্রিনে লম্বা চাপ দিন, Widgets চাপুন, তারপর Hisab Khata বাছুন।");
        p("s_widget_no", "Widget #%d", "উইজেট #%d");
        p("more", "+%d more", "+আরও %d");
    }

    static String get(String lang, String key) {
        String[] v = T.get(key);
        if (v == null) return key;
        return "bn".equals(lang) ? v[1] : v[0];
    }
}

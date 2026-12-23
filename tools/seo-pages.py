import json,os,html
OUT=__import__('os').path.join(__import__('os').path.dirname(__import__('os').path.abspath(__file__)),'..','web')
U='https://hisabbd.pages.dev/'
APK='https://github.com/prantohub/HisabKhata/releases/latest/download/HisabKhata.apk'
WIN='https://github.com/prantohub/HisabKhata/releases/download/windows/HisabKhata-Setup.exe'
P=[
dict(f='pos-software.html',nav='POS সফটওয়্যার',
 t='ফ্রি POS সফটওয়্যার বাংলাদেশ | দোকানের বিলিং ও বিক্রয় সফটওয়্যার – Hisab Khata',
 d='Hisab Khata সম্পূর্ণ ফ্রি POS সফটওয়্যার: দ্রুত বিক্রয়, ক্যাশ মেমো, থার্মাল রসিদ প্রিন্ট, স্টক আর বাকির হিসাব। Free POS software in Bangladesh for Android, Windows and web.',
 h1='ফ্রি POS সফটওয়্যার — দোকানের বিক্রয় ও বিলিং এক জায়গায়',
 lead='POS (Point of Sale) মানে কাউন্টারে বসে দ্রুত বিক্রি করা, মেমো দেওয়া আর দিনের শেষে হিসাব মেলানো। বাংলাদেশে ভালো POS সফটওয়্যারের দাম সাধারণত হাজার হাজার টাকা। Hisab Khata-র POS সম্পূর্ণ ফ্রি, কোনো লাইসেন্স ফি বা মাসিক চার্জ নেই।',
 sec=[('কাউন্টারে দ্রুত বিক্রয়','Quick Sale থেকে কয়েক সেকেন্ডে পণ্য বেছে বিক্রি করুন। ক্যাশ বিক্রয় আর বাকি বিক্রয় আলাদা থাকে, ডিসকাউন্ট আর VAT যোগ করা যায়, চাইলে পুরোনো পণ্য এক্সচেঞ্জও নেওয়া যায়।'),
      ('রসিদ ও ইনভয়েস প্রিন্ট','A4 ইনভয়েস, চালান আর থার্মাল প্রিন্টারের ছোট রসিদ, যেটা দরকার সেটা প্রিন্ট করুন। ইনভয়েস PDF বানিয়ে সরাসরি কাস্টমারের WhatsApp-এ পাঠানো যায়।'),
      ('বিক্রির সাথে সাথে স্টক আপডেট','প্রতিটা বিক্রয়ে স্টক নিজে থেকে কমে যায়। কোন পণ্য শেষ হয়ে আসছে, সেটা ড্যাশবোর্ড আর Out Of Stock রিপোর্টে দেখা যায়।'),
      ('দিনের হিসাব আর রিপোর্ট','আজকের বিক্রয়, ক্যাশ ইন হ্যান্ড, তারিখভিত্তিক বিক্রয় রিপোর্ট, কাস্টমারভিত্তিক বিক্রয় আর লাভের হিসাব এক ক্লিকে।'),
      ('যেকোনো ডিভাইসে','Windows কম্পিউটারে কাউন্টারের জন্য, Android মোবাইলে চলতে-ফিরতে, আর ব্রাউজারে যেকোনো জায়গা থেকে। একই হিসাব সব জায়গায়।')],
 who='সুপার শপ, মুদি দোকান, মোবাইল ও ইলেকট্রনিক্সের দোকান, কাপড় ও জুতার দোকান, কসমেটিকস, ফার্মেসি, হার্ডওয়্যার, স্টেশনারি, রেস্টুরেন্ট আর যেকোনো রিটেইল দোকান।',
 en='Hisab Khata is free POS (point of sale) software for shops in Bangladesh. Make quick cash and credit sales, print A4 invoices or thermal receipts, send invoices on WhatsApp as PDF, and keep stock updated automatically. Works on Windows PC, Android and in the browser, with no licence fee.',
 faq=[('ফ্রি POS সফটওয়্যারে কি কোনো লুকানো খরচ আছে?','না। Hisab Khata ডাউনলোড আর ব্যবহার করতে কোনো টাকা লাগে না, কোনো লাইসেন্স কী বা মাসিক চার্জও নেই।'),
      ('থার্মাল প্রিন্টারে রসিদ প্রিন্ট করা যাবে?','হ্যাঁ। কম্পিউটার বা মোবাইলে যে প্রিন্টার যুক্ত আছে, সেখানে ছোট রসিদ বা A4 ইনভয়েস প্রিন্ট করা যায়।'),
      ('একাধিক কাউন্টার বা শাখায় চালানো যাবে?','হ্যাঁ। শাখা যোগ করে প্রতিটা শাখার বিক্রয় আলাদা দেখা যায়, আর কর্মচারীদের আলাদা লগইন দেওয়া যায়।')]),
dict(f='accounting-software.html',nav='অ্যাকাউন্টিং সফটওয়্যার',
 t='ফ্রি অ্যাকাউন্টিং সফটওয়্যার বাংলাদেশ | হিসাবরক্ষণ সফটওয়্যার বাংলায় – Hisab Khata',
 d='ছোট ও মাঝারি ব্যবসার জন্য সম্পূর্ণ ফ্রি বাংলা অ্যাকাউন্টিং সফটওয়্যার: ভাউচার, লেজার, ক্যাশ বুক, ট্রায়াল ব্যালেন্স, ব্যালেন্স শিট আর লাভ-ক্ষতি। Free accounting software Bangladesh.',
 h1='ফ্রি অ্যাকাউন্টিং সফটওয়্যার — ব্যবসার পুরো হিসাবরক্ষণ বাংলায়',
 lead='অ্যাকাউন্টিং সফটওয়্যার দিয়ে আয়-ব্যয়, পাওনা-দেনা আর ব্যাংকের হিসাব নির্ভুলভাবে রাখা যায়, বছর শেষে আর খাতা মেলাতে বসতে হয় না। Hisab Khata ছোট দোকান থেকে একাধিক শাখার কোম্পানি পর্যন্ত সবার জন্য তৈরি, আর এটা সম্পূর্ণ ফ্রি।',
 sec=[('ভাউচার এন্ট্রি','Credit (Receipt) ভাউচার, Debit (Payment) ভাউচার, Journal আর Contra ভাউচার। চেক, ব্যাংক আর ক্যাশ, সব ধরনের লেনদেন।'),
      ('লেজার ও ক্যাশ বুক','অ্যাকাউন্টস লেজার, পার্টি লেজার, ক্যাশ বুক, ডে বুক আর ব্যাংক সামারি। যেকোনো তারিখের হিসাব মুহূর্তে।'),
      ('আর্থিক রিপোর্ট','ট্রায়াল ব্যালেন্স, ব্যালেন্স শিট (T-ledger সহ), ইনকাম স্টেটমেন্ট, আয়-ব্যয় বিবরণী আর চার্ট অফ অ্যাকাউন্টস।'),
      ('পাওনা ও দেনা','Accounts Receivable আর Accounts Payable আলাদা রিপোর্ট, গ্রুপভিত্তিক ডিউ লিস্ট আর ওপেনিং ব্যালেন্স।'),
      ('ব্যাংক ও ক্যাশ','একাধিক ব্যাংক অ্যাকাউন্ট আর মোবাইল ওয়ালেট, প্রতিটার ব্যালেন্স আলাদা। হাতে থাকা চেক আর পাস হওয়ার অপেক্ষায় থাকা চেকের তালিকা।'),
      ('অনুমোদন ও নিরাপত্তা','কর্মচারীর এন্ট্রি অ্যাডমিন অনুমোদন করে, কে কী বদলেছে তার আগের ও নতুন মানসহ নোটিফিকেশন আসে। ডেটা থাকে আপনার নিজের Google Drive-এ।')],
 who='দোকান, হোলসেলার, ডিস্ট্রিবিউটর, ট্রেডিং কোম্পানি, সার্ভিস ব্যবসা আর যেকোনো ছোট ও মাঝারি প্রতিষ্ঠান (SME), যারা ডাবল এন্ট্রি হিসাব রাখতে চান কিন্তু দামি সফটওয়্যার কিনতে চান না।',
 en='Hisab Khata is free accounting software for small and medium businesses in Bangladesh. Record receipt, payment, journal and contra vouchers, keep ledgers and the cash book, and get the trial balance, balance sheet and income statement instantly. Available in Bangla and English on Android, Windows and the web.',
 faq=[('অ্যাকাউন্টিং না জানলেও কি ব্যবহার করা যাবে?','হ্যাঁ। বিক্রয়, ক্রয় আর টাকা লেনদেন এন্ট্রি দিলেই সফটওয়্যার নিজে থেকে লেজার, ট্রায়াল ব্যালেন্স আর ব্যালেন্স শিট বানিয়ে দেয়।'),
      ('সফটওয়্যারটা কি বাংলায় চলে?','হ্যাঁ। উপরে EN / বাংলা বোতাম দিয়ে ভাষা বদলানো যায়।'),
      ('আমার হিসাবের ডেটা কি নিরাপদ?','আপনার ডেটা থাকে আপনার নিজের Google Drive-এ। আমরা সেটা দেখতে বা বিক্রি করতে পারি না।')]),
dict(f='inventory-software.html',nav='স্টক ও ইনভেন্টরি সফটওয়্যার',
 t='ফ্রি স্টক ও ইনভেন্টরি সফটওয়্যার | দোকানের মালামালের হিসাব – Hisab Khata',
 d='ফ্রি ইনভেন্টরি ম্যানেজমেন্ট সফটওয়্যার: প্রোডাক্ট, স্টক, সিরিয়াল/IMEI, শাখা ও স্টোরের মধ্যে ট্রান্সফার, স্টক রিপোর্ট। Free inventory and stock management software in Bangladesh.',
 h1='ফ্রি স্টক ও ইনভেন্টরি সফটওয়্যার — কোন মাল কত আছে, সবসময় জানুন',
 lead='দোকানে কোন পণ্য কতটা আছে, কোনটা শেষ হয়ে যাচ্ছে আর কোনটা অনেকদিন পড়ে আছে, সেটা না জানলে টাকা আটকে যায়। Hisab Khata ক্রয় আর বিক্রয়ের সাথে সাথে স্টক হিসাব করে, তাই হাতে গোনার দরকার পড়ে না।',
 sec=[('প্রোডাক্ট তালিকা','গ্রুপ, ব্র্যান্ড, ক্যাটাগরি আর মডেলসহ পণ্য যোগ করুন। প্রতিটা পণ্যের দাম, ইউনিট আর ওয়ারেন্টি রাখা যায়।'),
      ('সিরিয়াল ও IMEI','মোবাইল আর ইলেকট্রনিক্সের জন্য প্রতিটা সেটের সিরিয়াল বা IMEI ধরে হিসাব। কোন সেট কবে কার কাছে বিক্রি হয়েছে, সেটাও খুঁজে পাওয়া যায়। RMA ও ওয়ারেন্টি ক্লেইমের ব্যবস্থাও আছে।'),
      ('শাখা ও স্টোর ট্রান্সফার','এক শাখা থেকে আরেক শাখায় বা একই দোকানের এক স্টোর থেকে আরেক স্টোরে মাল পাঠান। প্রতিটা জায়গার স্টক আলাদা থাকে।'),
      ('স্টক রিপোর্ট','বর্তমান স্টক, খরচসহ স্টকের মূল্য, প্রোডাক্ট লেজার, তারিখভিত্তিক মাল আসা-যাওয়া, সাপ্লায়ারভিত্তিক স্টক আর শেষ হয়ে যাওয়া পণ্যের তালিকা।'),
      ('ক্রয় ও রিটার্ন','সাপ্লায়ার থেকে ক্রয়, ক্রয় ফেরত আর বিক্রয় ফেরত। প্রতিটা এন্ট্রি স্টক আর সাপ্লায়ারের দেনা দুটোই আপডেট করে।')],
 who='মোবাইল শপ, ইলেকট্রনিক্স শোরুম, কম্পিউটার দোকান, মুদি ও সুপার শপ, ফার্মেসি, হার্ডওয়্যার, কাপড়ের দোকান, ডিস্ট্রিবিউটর আর গুদাম।',
 en='Hisab Khata is free inventory and stock management software for businesses in Bangladesh. Track products by group, brand and model, record serial and IMEI numbers, move stock between branches and stores, and see current stock, stock value and out-of-stock lists at any time.',
 faq=[('মোবাইলের IMEI ধরে স্টক রাখা যাবে?','হ্যাঁ। প্রতিটা সেটের IMEI বা সিরিয়াল এন্ট্রি দেওয়া যায়, আর বিক্রির সময় সেটা ইনভয়েসে থাকে।'),
      ('একাধিক গোডাউন বা শাখার স্টক আলাদা দেখা যাবে?','হ্যাঁ। শাখা আর স্টোরভিত্তিক স্টক আলাদা থাকে, আর তাদের মধ্যে ট্রান্সফার করা যায়।'),
      ('স্টক শেষ হলে কীভাবে জানব?','ড্যাশবোর্ডে Out Of Stock সংখ্যা দেখায়, আর আলাদা রিপোর্টে শেষ হওয়া পণ্যের তালিকা পাওয়া যায়।')]),
dict(f='baki-khata.html',nav='বাকির খাতা ও ডিউ লিস্ট',
 t='বাকির খাতা অ্যাপ ফ্রি | ডিজিটাল খাতা ও ডিউ লিস্ট – Hisab Khata',
 d='কাগজের বাকির খাতার বদলে ফ্রি ডিজিটাল খাতা: কাস্টমারের বাকি, সাপ্লায়ারের দেনা, ডিউ লিস্ট আর পার্টি লেজার, WhatsApp-এ পাঠানো যায়। Free digital baki khata app in Bangladesh.',
 h1='বাকির খাতা — কাস্টমারের বাকি আর দেনার হিসাব এখন ডিজিটাল',
 lead='বাকিতে বিক্রি বাংলাদেশের দোকানের রোজকার ঘটনা। কিন্তু কাগজের খাতা হারায়, ভেজে যায়, আর মাস শেষে কাস্টমারের সাথে হিসাব নিয়ে তর্ক হয়। Hisab Khata-র ডিজিটাল খাতায় প্রতিটা বাকি, জমা আর বাকি থাকা টাকা তারিখসহ লেখা থাকে।',
 sec=[('কাস্টমারের বাকি','বাকি বিক্রয় দিলেই কাস্টমারের খাতায় যোগ হয়, টাকা জমা দিলে কমে যায়। কার কাছে কত পাওনা, এক নজরে।'),
      ('সাপ্লায়ারের দেনা','কোন সাপ্লায়ারকে কত টাকা দিতে হবে, সেটাও আলাদা হিসাবে থাকে। পেমেন্ট দিলে দেনা কমে যায়।'),
      ('ডিউ লিস্ট','সব পাওনা আর দেনা গ্রুপ অনুযায়ী আলাদা তালিকায়, মোবাইল নম্বরসহ। শাখাভিত্তিক ডিউ লিস্ট আর বিল ধরে বকেয়া তালিকাও পাওয়া যায়।'),
      ('পার্টি লেজার ও স্টেটমেন্ট','যেকোনো কাস্টমারের পুরো লেনদেনের স্টেটমেন্ট প্রিন্ট বা PDF করে দেখান। তর্কের বদলে হিসাব পরিষ্কার।'),
      ('WhatsApp-এ পাঠান','ইনভয়েস PDF আর ব্যাংক অ্যাকাউন্টের তথ্য সরাসরি কাস্টমারের WhatsApp-এ পাঠানো যায়, যাতে তিনি সময়মতো টাকা দিতে পারেন।')],
 who='মুদি দোকান, ফার্মেসি, হোলসেল, মোবাইলের দোকান, কৃষি উপকরণের দোকান, ডিলার আর যারা নিয়মিত বাকিতে কেনাবেচা করেন।',
 en='Hisab Khata is a free digital baki khata (credit ledger) for shops in Bangladesh. Keep customer dues and supplier payables, see a due list with phone numbers, print party statements and send invoices on WhatsApp, replacing the paper credit book.',
 faq=[('বাকির খাতা অ্যাপ কি ফ্রি?','হ্যাঁ, Hisab Khata সম্পূর্ণ ফ্রি।'),
      ('মোবাইল হারিয়ে গেলে কি হিসাব হারিয়ে যাবে?','না। হিসাব থাকে আপনার Google Drive-এ। নতুন মোবাইলে একই Gmail দিয়ে লগইন করলে সব ফিরে আসে।'),
      ('কাস্টমারকে তার বাকির হিসাব দেখানো যাবে?','হ্যাঁ। পার্টি লেজার প্রিন্ট বা PDF করে দেওয়া যায়, আর ইনভয়েস WhatsApp-এ পাঠানো যায়।')]),
dict(f='dokan-hisab.html',nav='দোকানের হিসাব',
 t='দোকানের হিসাব রাখার অ্যাপ ও সফটওয়্যার ফ্রি | মোবাইল শপ, মুদি দোকান – Hisab Khata',
 d='দোকানের হিসাব রাখার সহজ ও ফ্রি অ্যাপ: বিক্রয়, ক্রয়, খরচ, লাভ-ক্ষতি, স্টক আর বাকি। মোবাইল শপ, মুদি দোকান, ফার্মেসি, কাপড়ের দোকানের জন্য। Shop accounting app Bangladesh.',
 h1='দোকানের হিসাব রাখার ফ্রি অ্যাপ — খাতা কলম ছাড়াই',
 lead='দিন শেষে ক্যাশ মেলে না, মাস শেষে বোঝা যায় না লাভ হলো নাকি লস? Hisab Khata দিয়ে দোকানের প্রতিটা বিক্রয়, ক্রয় আর খরচ লিখে রাখলে লাভ-ক্ষতি, ক্যাশ আর স্টক নিজে থেকেই হিসাব হয়ে যায়।',
 sec=[('মোবাইল ও ইলেকট্রনিক্স শপ','IMEI ধরে স্টক, ওয়ারেন্টি ও RMA, এক্সচেঞ্জ, সাপ্লায়ারের দাম তুলনা আর মডেলভিত্তিক বিক্রয় রিপোর্ট।'),
      ('মুদি ও সুপার শপ','দ্রুত বিক্রয়, বাকির খাতা, দৈনিক ক্যাশ, শেষ হয়ে আসা মালের তালিকা।'),
      ('ফার্মেসি','ওষুধের স্টক, সাপ্লায়ার আর কোম্পানির দেনা, দৈনিক বিক্রয় আর লাভ।'),
      ('কাপড়, জুতা ও কসমেটিকস','ব্র্যান্ড ও ক্যাটাগরি অনুযায়ী পণ্য, এক্সচেঞ্জ, ডিসকাউন্ট আর মৌসুমি বিক্রয়ের রিপোর্ট।'),
      ('হোলসেল ও ডিস্ট্রিবিউটর','বড় ইনভয়েস, চালান, ডেলিভারি, একাধিক শাখা আর বিক্রয়কর্মীর আলাদা লগইন।'),
      ('খরচ ও লাভ','দোকান ভাড়া, বিদ্যুৎ বিল, কর্মচারীর বেতনসহ সব খরচ। মাসিক লাভ আর খরচের গ্রাফ ড্যাশবোর্ডে।')],
 who='যেকোনো আকারের দোকান: একজন মালিক চালান এমন ছোট দোকান থেকে শুরু করে কয়েকটা শাখা আর কর্মচারীসহ বড় শোরুম।',
 en='Hisab Khata is a free shop accounting app for Bangladesh. Record every sale, purchase and expense, and see profit, cash in hand, stock and dues automatically. Made for mobile shops, grocery stores, pharmacies, clothing stores, wholesalers and distributors.',
 faq=[('দোকানের হিসাব রাখতে কি কম্পিউটার লাগবে?','না। Android মোবাইলেই পুরো হিসাব চালানো যায়। চাইলে কম্পিউটার বা ব্রাউজারেও একই হিসাব খোলা যায়।'),
      ('কর্মচারী হিসাব লিখলে মালিক কি দেখতে পাবেন?','হ্যাঁ। কর্মচারী কী যোগ বা বদল করেছেন, আগের ও নতুন মানসহ মালিকের নোটিফিকেশনে আসে।'),
      ('দোকানের লাভ কীভাবে দেখব?','ড্যাশবোর্ডে এই মাসের লাভ আর খরচ দেখায়, আর Income Statement রিপোর্টে বিস্তারিত পাওয়া যায়।')]),
dict(f='billing-software.html',nav='বিলিং ও ইনভয়েস সফটওয়্যার',
 t='ফ্রি বিলিং ও ইনভয়েস সফটওয়্যার | ক্যাশ মেমো, চালান – Hisab Khata',
 d='ফ্রি বিলিং সফটওয়্যার: প্রফেশনাল ইনভয়েস, ক্যাশ মেমো, চালান, থার্মাল রসিদ আর WhatsApp-এ PDF ইনভয়েস। Free billing and invoice software in Bangladesh.',
 h1='ফ্রি বিলিং ও ইনভয়েস সফটওয়্যার — সুন্দর মেমো, এক ক্লিকে',
 lead='হাতে লেখা মেমো দেখতে অগোছালো লাগে, ভুলও হয়। Hisab Khata আপনার দোকানের নাম, লোগো আর ঠিকানাসহ প্রফেশনাল ইনভয়েস বানায়, যোগ-বিয়োগ নিজে করে, আর প্রিন্ট বা WhatsApp-এ পাঠাতে দেয়।',
 sec=[('ইনভয়েস ও ক্যাশ মেমো','কোম্পানির তথ্যসহ ইনভয়েস, ডিসকাউন্ট, VAT, অতিরিক্ত চার্জ আর মোট টাকা কথায়।'),
      ('চালান ও ডেলিভারি','ডেলিভারি চালান আলাদা প্রিন্ট করুন, পণ্যের সিরিয়ালসহ।'),
      ('থার্মাল রসিদ','POS প্রিন্টারের জন্য ছোট রসিদ, কাউন্টারে দ্রুত দেওয়ার জন্য।'),
      ('WhatsApp-এ PDF','ইনভয়েস PDF বানিয়ে কাস্টমারের নম্বরে সরাসরি WhatsApp-এ পাঠান।'),
      ('অনলাইনে ইনভয়েস দেখা','কাস্টমার লিংক থেকে নিজের ইনভয়েস দেখতে পারেন।')],
 who='দোকান, শোরুম, সার্ভিস সেন্টার, হোলসেল, সাপ্লায়ার আর যারা প্রতিদিন মেমো বা ইনভয়েস দেন।',
 en='Hisab Khata is free billing and invoice software for Bangladesh. Create professional invoices, cash memos, delivery challans and thermal receipts with your shop name and logo, and share invoices on WhatsApp as PDF.',
 faq=[('ইনভয়েসে দোকানের লোগো দেওয়া যাবে?','হ্যাঁ। কোম্পানির তথ্যে নাম, ঠিকানা আর লোগো দিলে সব ইনভয়েসে সেটা দেখায়।'),
      ('ইনভয়েস কি বাংলায় প্রিন্ট করা যাবে?','হ্যাঁ, বাংলা ও ইংরেজি দুই ভাষাতেই।'),
      ('বিলিং সফটওয়্যারটা কি ফ্রি?','হ্যাঁ, সম্পূর্ণ ফ্রি।')]),
]
CSS='''*{box-sizing:border-box}body{margin:0;font-family:'Hind Siliguri',Manrope,system-ui,sans-serif;color:#2b1d1f;background:#fbf6ef;line-height:1.65}
a{color:#b3122e}header{background:linear-gradient(135deg,#6e0a1c,#b3122e);color:#fff}
.w{max-width:980px;margin:0 auto;padding:0 18px}.top{display:flex;align-items:center;justify-content:space-between;padding:14px 0;gap:10px;flex-wrap:wrap}
.brand{display:flex;align-items:center;gap:10px;color:#fff;text-decoration:none;font:800 20px Manrope,sans-serif}.brand img{width:38px;height:38px;border-radius:10px}
.open{background:#ffb21a;color:#3d0610;text-decoration:none;font-weight:800;padding:9px 16px;border-radius:12px}
.hero{padding:26px 0 34px}.hero h1{margin:0 0 12px;font-size:clamp(26px,5vw,38px);line-height:1.25}.hero p{margin:0;font-size:17px;max-width:46em;color:#ffe9ea}
.cta{display:flex;flex-wrap:wrap;gap:10px;margin-top:18px}.cta a{text-decoration:none;font-weight:800;padding:11px 18px;border-radius:12px;background:#fff;color:#7a0b1f}.cta a.g{background:#25a35a;color:#fff}.cta a.k{background:#1f2937;color:#fff}
main{padding:26px 0}.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:14px}
.card{background:#fff;border-radius:16px;padding:16px 18px;box-shadow:0 4px 18px rgba(60,10,20,.06)}.card h3{margin:0 0 6px;color:#b3122e;font-size:18px}.card p{margin:0;font-size:15px}
h2{color:#7a0b1f;font-size:24px;margin:30px 0 10px}.who{background:#fff;border-left:5px solid #b3122e;padding:14px 18px;border-radius:10px}
.en{font-family:Manrope,sans-serif;color:#5a4a4c;font-size:15px}
details{background:#fff;border-radius:12px;padding:12px 16px;margin:8px 0}summary{cursor:pointer;font-weight:700}details p{margin:8px 0 0}
.more{display:flex;flex-wrap:wrap;gap:8px}.more a{background:#fff;border:1px solid #ecd9d2;border-radius:999px;padding:7px 14px;text-decoration:none;font-weight:600}
footer{background:#2b1d1f;color:#e9dcd6;padding:22px 0;margin-top:30px;font-size:14px}footer a{color:#ffd27a}
'''
def page(p):
    faqld=json.dumps({"@context":"https://schema.org","@type":"FAQPage","mainEntity":[{"@type":"Question","name":q,"acceptedAnswer":{"@type":"Answer","text":a}} for q,a in p['faq']]},ensure_ascii=False)
    bc=json.dumps({"@context":"https://schema.org","@type":"BreadcrumbList","itemListElement":[{"@type":"ListItem","position":1,"name":"Hisab Khata","item":U},{"@type":"ListItem","position":2,"name":p['nav'],"item":U+p['f']}]},ensure_ascii=False)
    app=json.dumps({"@context":"https://schema.org","@type":"SoftwareApplication","name":"Hisab Khata","alternateName":"হিসাব খাতা","applicationCategory":"BusinessApplication","operatingSystem":"Android, Windows, Web","url":U+p['f'],"description":p['d'],"offers":{"@type":"Offer","price":"0","priceCurrency":"BDT"}},ensure_ascii=False)
    e=html.escape
    cards=''.join('<div class="card"><h3>%s</h3><p>%s</p></div>'%(e(a),e(b)) for a,b in p['sec'])
    faq=''.join('<details><summary>%s</summary><p>%s</p></details>'%(e(q),e(a)) for q,a in p['faq'])
    more=''.join('<a href="%s">%s</a>'%(o['f'],e(o['nav'])) for o in P if o is not p)
    return f'''<!doctype html>
<html lang="bn">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{e(p['t'])}</title>
<meta name="description" content="{e(p['d'])}">
<meta name="robots" content="index,follow">
<link rel="canonical" href="{U}{p['f']}">
<link rel="icon" type="image/png" href="icons/favicon-48.png">
<meta name="theme-color" content="#b3122e">
<meta property="og:type" content="website"><meta property="og:site_name" content="Hisab Khata">
<meta property="og:title" content="{e(p['t'])}"><meta property="og:description" content="{e(p['d'])}">
<meta property="og:url" content="{U}{p['f']}"><meta property="og:image" content="{U}og-image.jpg">
<meta name="twitter:card" content="summary_large_image">
<link rel="preconnect" href="https://fonts.googleapis.com"><link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Hind+Siliguri:wght@500;600;700&family=Manrope:wght@600;800&display=swap" rel="stylesheet">
<style>{CSS}</style>
<script type="application/ld+json">{app}</script>
<script type="application/ld+json">{faqld}</script>
<script type="application/ld+json">{bc}</script>
</head>
<body>
<header><div class="w">
<div class="top"><a class="brand" href="./"><img src="icons/icon-192.png" alt="Hisab Khata logo" width="38" height="38">Hisab Khata</a><a class="open" href="./">ফ্রি শুরু করুন →</a></div>
<div class="hero"><h1>{e(p['h1'])}</h1><p>{e(p['lead'])}</p>
<div class="cta"><a href="./">ব্রাউজারে খুলুন (ফ্রি)</a><a class="g" href="{APK}" rel="noopener">Android অ্যাপ ডাউনলোড</a><a class="k" href="{WIN}" rel="noopener">Windows (PC) ডাউনলোড</a></div></div>
</div></header>
<main class="w">
<h2>যা যা পাবেন</h2>
<div class="grid">{cards}</div>
<h2>কাদের জন্য</h2>
<p class="who">{e(p['who'])}</p>
<h2>কেন Hisab Khata</h2>
<div class="grid">
<div class="card"><h3>সম্পূর্ণ ফ্রি</h3><p>কোনো লাইসেন্স ফি, সেটআপ চার্জ বা মাসিক বিল নেই।</p></div>
<div class="card"><h3>আপনার ডেটা আপনার কাছে</h3><p>সব হিসাব আপনার নিজের Google Drive-এ জমা থাকে।</p></div>
<div class="card"><h3>Android, Windows ও ওয়েব</h3><p>একই হিসাব মোবাইল, কম্পিউটার আর ব্রাউজারে।</p></div>
<div class="card"><h3>বাংলা ও ইংরেজি</h3><p>এক ক্লিকে ভাষা বদলান, ইনভয়েসও দুই ভাষায়।</p></div>
</div>
<p class="en">{e(p['en'])}</p>
<h2>সাধারণ প্রশ্ন</h2>
{faq}
<h2>আরও দেখুন</h2>
<div class="more"><a href="./">Hisab Khata হোম</a>{more}</div>
</main>
<footer><div class="w">© Hisab Khata · PrantoHub · <a href="./">hisabbd.pages.dev</a> · <a href="privacy.html">Privacy Policy</a> · <a href="terms.html">Terms</a><br>Developed By Pranto Rahman · Hotline: +880 1568-393380 · dailyhisabkhata@gmail.com</div></footer>
</body>
</html>
'''
for p in P:
    open(os.path.join(OUT,p['f']),'w',encoding='utf-8').write(page(p))
sm=['<?xml version="1.0" encoding="UTF-8"?>','<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">','  <url><loc>%s</loc><lastmod>2026-12-20</lastmod><priority>1.0</priority></url>'%U]
for p in P: sm.append('  <url><loc>%s%s</loc><lastmod>2026-12-20</lastmod><priority>0.8</priority></url>'%(U,p['f']))
for f in ['privacy.html','terms.html']: sm.append('  <url><loc>%s%s</loc><lastmod>2026-12-20</lastmod><priority>0.3</priority></url>'%(U,f))
sm.append('</urlset>');open(os.path.join(OUT,'sitemap.xml'),'w').write('\n'.join(sm)+'\n')
urls=[U]+[U+p['f'] for p in P]+[U+'privacy.html',U+'terms.html']
open(os.path.join(OUT,'sitemap.txt'),'w').write('\n'.join(urls)+'\n')
json.dump([[p['f'],p['nav']] for p in P],open(__import__('os').devnull,'w'),ensure_ascii=False)
print('ok',len(P))

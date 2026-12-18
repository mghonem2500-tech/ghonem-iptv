# سياسة الخصوصية · Privacy Policy

GhonemTv مشغل IPTV. لا يجمع التطبيق أي بيانات عنك، ولا يرسل شيئاً إلى المطوّر.

## ما يُخزَّن على الجهاز
- اسم المستخدم وكلمة المرور الخاصان بالاشتراك يُخزَّنان في ملف إعدادات التطبيق نفسه على جهازك، **غير مشفّرين**، ويُرسَلان فقط إلى عنوان السيرفر المضبوط داخل التطبيق، وهو السيرفر الذي يوفّره مزوّد الاشتراك.
- المفضلة والإعدادات وسجلّ المشاهدة تُخزَّن على الجهاز وحده.
- لا توجد تحليلات، ولا إعلانات، ولا تتبّع، ولا حساب على أي خدمة تابعة لنا.

## الجهات التي يتصل بها التطبيق
1. سيرفر الاشتراك المضبوط في التطبيق، لجلب القنوات والأفلام والصور والبثّ. التطبيق يستخدم العنوان الذي يقدّمه المزوّد كما هو: إن كان العنوان `http` فالاتصال غير مشفّر، وإن كان `https` فمشفّر.
2. `github.com` و`raw.githubusercontent.com` و`api.github.com` للتحقق من وجود إصدار أحدث فقط. هذا الطلب لا يحمل أي بيانات شخصية.
3. `wa.me` عند الضغط على سطر التواصل عبر واتساب في شاشة الدخول فقط، ولا يحمل سوى رقم التواصل.
4. عند تشغيل خيار «DNS سريع» من الإعدادات فقط: يُنشئ التطبيق نفقاً لا يحمل سوى عنوانَي خادم الأسماء `1.1.1.1` و`1.0.0.1`، وتُرسَل استعلامات DNS إليهما غير مشفّرة. بقية حركة الشبكة لا تدخل النفق. الخيار متوقف افتراضياً، وإيقافه يعيد DNS إلى النظام.

حذف التطبيق يحذف كل ما خزّنه على الجهاز.

## الرقابة الأبوية ودليل البرامج
- الرقم السري للرقابة الأبوية مكوّن من أربعة أرقام، ويُخزَّن على جهازك كبصمة SHA-256 مع ملح عشوائي خاص بكل تثبيت، ولا يُخزَّن نصاً صريحاً ولا يُرسَل إلى أي جهة. ويمكن استخدام كلمة مرور الاشتراك لإزالة رقم سري منسي، وهذا يلغي الرقم السري وكل القيود المفروضة معه.
- دليل البرامج متوقف افتراضياً. عند تشغيله يطلب التطبيق ملف الدليل (XMLTV) من سيرفر مزوّد الاشتراك نفسه، ولا يذهب هذا الطلب إلى أي جهة أخرى.
- الرقابة الأبوية ودليل البرامج متوقفتان افتراضياً، ولا يعمل أيٌّ منهما قبل أن يشتغّله المستخدم من الإعدادات.

## English

GhonemTv is an IPTV player. It does not collect any data about you and sends nothing to the developer.

### Stored on the device
- The subscription username and password are stored in the app's own preferences file on your device, **unencrypted**, and are sent only to the server address configured in the app, which is the server your subscription provider gives you.
- Favourites, settings and watch progress stay on the device.
- No analytics, no ads, no tracking, and no account on any service of ours.

### What the app connects to
1. The subscription server configured in the app, for channels, films, images and playback. The app uses the address the provider supplies as it is: an `http` address means that connection is unencrypted, `https` means it is encrypted.
2. `github.com`, `raw.githubusercontent.com` and `api.github.com`, only to check whether a newer version exists. That request carries no personal data.
3. `wa.me`, only when the WhatsApp contact line on the sign-in screen is tapped, and it carries nothing but the contact number.
4. Only when the "fast DNS" option is switched on in settings: the app creates a tunnel that carries only the two name-server addresses `1.1.1.1` and `1.0.0.1`, and DNS queries go to them unencrypted. No other traffic enters the tunnel. The option is off by default, and turning it off returns DNS to the system.

### Parental lock and TV guide
- The parental PIN is a four-digit code stored on your device as a salted SHA-256 hash with a random salt created for each installation. It is never stored in plain text and never transmitted. The subscription password can clear a forgotten PIN, which removes the PIN and every restriction set with it.
- The TV guide is off by default. When it is switched on, the app requests the guide file (XMLTV) from the subscription provider's own server, and that request goes nowhere else.
- Both the parental lock and the TV guide are off by default, and neither does anything until the user turns it on in settings.

Uninstalling the app removes everything it stored on the device.

_Last updated: 18 December 2026_

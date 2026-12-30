# Pluto Channels (Android & Android TV)

تطبيق **Android و Android TV** متكامل مبني بلغة **Kotlin + Jetpack Compose + Material 3 + Media3 ExoPlayer**، مستوحى ومطوّر من مشروع [maddox/pluto-for-channels](https://github.com/maddox/pluto-for-channels) (المؤرشف في يوليو 2026)، مع حل مشكلة تعدد الجلسات عبر **خادم Proxy ذكي مدمج (Smart Multi-Tuner Pool)**.

---

## أبرز المميزات | Key Features

- **تصفح القنوات وبحث فوري** مع تصفية حسب التصنيف والمفضلة وعرض البرنامج الحالي وشريط التقدم.
- **دليل برامج تفاعلي (EPG)** يعرض البرامج الحالية والقادمة ورمز الحلقة (`S1E3`) والوصف الكامل.
- **مشغل بث مباشر مدمج (Media3 ExoPlayer)** يدعم HLS مع التبديل بين القنوات، كتم الصوت، تغيير نسبة العرض، وإعادة المحاولة عند الخطأ.
- **خادم HTTP / Proxy ذكي مدمج** يعمل كـ Foreground Service على الهاتف أو جهاز Android TV:
  - `GET /playlist.m3u` — **رابط M3U واحد ذكي (موصى به)** لـ Channels DVR يوزّع الجلسات تلقائياً على الموالفات المتاحة.
  - `GET /stream/{channelId}.m3u8` — نقطة توجيه ذكية (`302`) تحجز جلسة موالف جاهزة وتعيد تدوير الجلسات الخاملة.
  - `GET /tuner-{1..12}-playlist.m3u` — **توافق كامل 100%** مع النظام الكلاسيكي لـ `maddox/pluto-for-channels`.
  - `GET /epg.xml` — دليل XMLTV مشترك ومحسّن بوسوم `series-id` و`episode-num` و`category` المطابقة تماماً للمشروع الأصلي.
  - `GET /api/status` — حالة الخادم والموالفات بصيغة JSON.
  - `GET /` — صفحة ويب أنيقة لنسخ الروابط بنقرة واحدة من المتصفح على نفس الشبكة.
- **واجهة ثنائية اللغة فورية**: العربية (`RTL` افتراضياً) والإنجليزية (`LTR`).
- **دعم Android TV**: إعلان `LEANBACK_LAUNCHER`، بانر مخصص، تنقل بريموت التحكم (D-Pad Focus)، وشريط تنقل جانبي للشاشات العريضة.
- **تصدير ومشاركة الملفات**: حفظ `playlist.m3u` و`epg.xml` مباشرة عبر Storage Access Framework أو مشاركتها.
- **وضع المعاينة التجريبي التلقائي**: في حال تعذّر الوصول لـ API Pluto TV الإقليمي (أو دون حساب)، يعمل التطبيق بسلاسة بقائمة معاينة وروابط HLS عامة للاختبار.

---

## الربط مع Channels DVR Server

1. افتح تبويب **الموالفات (Tuners)** وتأكد من تشغيل الخادم المحلي.
2. في Channels DVR أضف **Custom Channels** واختر **Custom URL**.
3. الصق رابط **`http://<device-ip>:8080/playlist.m3u`** واضبط **Stream Limit** على عدد الموالفات (مثلاً `12`).
4. الصق رابط **`http://<device-ip>:8080/epg.xml`** واضبط التحديث كل **6 ساعات**.

*(وإذا كنت تفضّل الطريقة الكلاسيكية، يمكنك استخدام الروابط `/tuner-1-playlist.m3u` حتى `/tuner-12-playlist.m3u` مع Stream Limit = 1 لكل مصدر.)*

---

## البناء والاختبار | Build & Test

```bash
cd PlutoChannelsApp
gradle testDebugUnitTest assembleDebug
```

الناتج:
`app/build/outputs/apk/debug/app-debug.apk`

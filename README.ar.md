<div dir="rtl">

# إصلاح العربي في إنستقرام

[![آخر إصدار](https://img.shields.io/github/v/release/i7xre/instagram-bidi-patches)](https://github.com/i7xre/instagram-bidi-patches/releases/latest) [![الرخصة](https://img.shields.io/badge/license-GPLv3-blue)](LICENSE)

[English](README.md)

تستخدم إنستقرام بالإنجليزي والكلام العربي يطلع لك ملخبط؟ هذا الباتش يصلحه، والإنجليزي يبقى مثل ما هو.

| قبل | بعد |
| :---: | :---: |
| ![خانة الرسالة قبل الإصلاح: الكلام من اليسار وترتيبه ملخبط](docs/images/message-box-before.png) | ![خانة الرسالة بعد الإصلاح: الكلام من اليمين وبترتيبه الصح](docs/images/message-box-after.png) |

يشتغل على [Morphe](https://morphe.software)، لحاله أو مع [Piko](https://github.com/crimera/piko).

## وش يصلح؟

الرسائل، التعليقات، خانة الكتابة، قائمة المحادثات، البايو، ووصف المنشورات.

| | قبل | بعد |
| :--- | :---: | :---: |
| **خانة التعليق** | ![خانة التعليق قبل](docs/images/comment-box-before.png) | ![خانة التعليق بعد](docs/images/comment-box-after.png) |
| **التعليقات** | ![التعليقات قبل](docs/images/comments-before.png) | ![التعليقات بعد](docs/images/comments-after.png) |
| **وصف المنشور** | ![وصف المنشور قبل](docs/images/caption-before.png) | ![وصف المنشور بعد](docs/images/caption-after.png) |
| **البايو** | ![البايو قبل](docs/images/bio-arabic-before.png) | ![البايو بعد](docs/images/bio-arabic-after.png) |

الصور حقيقية من إنستقرام 461، بدون الباتش ومع الإصدار 1.1.4. أسماء وصور أصحاب التعليقات مغطّاة.

## اللغات

العربية، العبرية، الفارسية، الأردية، الكردية (السورانية)، البشتوية، السندية، الأويغورية، البنجابية (الشاهمخية)، الكشميرية، اليديشية، الديفيهية، السريانية، النكو، والفولانية (أدلم).

الباتش يشوف الحروف نفسها، مو قائمة لغات، فأي لغة ثانية بنفس هذي الحروف تتصلح بعد. العربي والعبري والفارسي والأردو مجرّبة داخل إنستقرام نفسه، والباقي بالاختبارات الآلية.

| | قبل | بعد |
| :--- | :---: | :---: |
| **الفارسية** | ![بايو فارسي قبل](docs/images/bio-persian-before.png) | ![بايو فارسي بعد](docs/images/bio-persian-after.png) |
| **الأردية** | ![بايو أردو قبل](docs/images/bio-urdu-before.png) | ![بايو أردو بعد](docs/images/bio-urdu-after.png) |
| **العبرية** | ![بايو عبري قبل](docs/images/bio-hebrew-before.png) | ![بايو عبري بعد](docs/images/bio-hebrew-after.png) |

## التركيب

1. افتح [هذا الرابط](https://morphe.software/add-source?github=i7xre/instagram-bidi-patches) من جوالك عشان ينضاف المصدر في Morphe Manager.
2. تبيه مع Piko؟ فعّل Expert mode واختر المصدرين.
3. استخدم نفس نسخة إنستقرام اللي يطلبها Morphe Manager، وخلّ **Fix bidirectional text** مفعّل.

نزل تحديث لإنستقرام أو Piko أو الباتش؟ أعد نفس الخطوات، وثبّته فوق القديم بدون حذف.

## النسخ المدعومة

<span dir="ltr">456.0.0.53.78</span> و <span dir="ltr">458.0.0.58.163</span> و <span dir="ltr">461.0.0.0.0</span>

## أشياء باقي ما انحلّت

- علامة `@` أحيانًا تطلع يمين الاسم الإنجليزي داخل تعليق عربي.
- الكلام يصير من اليمين إذا بدأ بحرف عربي أو كان أكثر من نص كلماته عربي. يعني `minecraft هي لعبتي` تنضبط، بس اللي أغلبه إنجليزي مثل `Game of Thrones أفضل مسلسل` يبقى من اليسار، والجملة الإنجليزية القصيرة اللي فيها اسم عربي طويل ممكن تنقلب.
- الواجهة العربية مجرّبة على 461 فقط، وباقي ما جرّبت فيها الرسائل داخل المحادثة والإشعارات.

لقيت شي ملخبط؟ افتح [Issue](https://github.com/i7xre/instagram-bidi-patches/issues) وحط صورة، بس غطّ محادثاتك الخاصة.

---

الرخصة GPLv3 مع شروط [NOTICE](NOTICE). المشروع ما له علاقة بإنستقرام أو Meta أو Morphe أو Piko.

</div>

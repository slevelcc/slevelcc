# slevelcc

<img src="assets/logo.svg" alt="S level cc" width="180">

छात्रों के लिए हिंदी गणित और विज्ञान के इंटरैक्टिव पाठों की वेबसाइट और installable PWA।

## क्या शामिल है

- `index.html` विषयों की खोज, श्रेणी फ़िल्टर और lesson links देता है।
- सभी पाठ `lessons/` में सीधे अपलोड करें; अलग-अलग श्रेणी के फ़ोल्डर बनाने की ज़रूरत नहीं है। वेबसाइट और Android ऐप इस फ़ोल्डर की HTML फ़ाइलें अपने-आप सूचीबद्ध करते हैं।
- हर पाठ का कार्ड शीर्षक HTML के `<title>` से लेता है। श्रेणी `<meta name="category" content="...">` से तय की जा सकती है; यह न होने पर फ़ाइल नाम, शीर्षक और keywords से अपने-आप अनुमान लगाया जाता है।
- पहचानी जाने वाली श्रेणियाँ: बीजगणित, अंकगणित, ज्यामिति, त्रिकोणमिति, प्रायिकता और भौतिकी। पहचान बेहतर करने के लिए हिंदी/अंग्रेज़ी विषय-संबंधित शब्द फ़ाइल नाम या `<meta name="keywords">` में रखें।
- PWA assets `assets/` में हैं।
- `manifest.webmanifest`, `service-worker.js` और SVG icons Android पर ऐप की तरह install होने और पहले से कैश किए पाठ ऑफलाइन खोलने में मदद करते हैं।
- होम पेज से [slevelcc YouTube चैनल](https://www.youtube.com/@slevelcc) खोला जा सकता है। वीडियो YouTube पर चलेंगे और इंटरनेट कनेक्शन चाहिए।

## Android पर इंस्टॉल करें

साइट को HTTPS पर खोलें, फिर Chrome के **ऐप इंस्टॉल करें** बटन या Chrome मेन्यू के **ऐप इंस्टॉल करें / होम स्क्रीन पर जोड़ें** विकल्प को चुनें। ऐप पहली बार ऑनलाइन खुलने के बाद पाठों को ऑफलाइन पढ़ने के लिए कैश करता है। YouTube वीडियो और बाहरी CDN सुविधाओं के लिए इंटरनेट आवश्यक है।

स्थानीय परीक्षण के लिए repository root में कोई static HTTP server चलाएँ; PWA सुविधाएँ `localhost` या HTTPS पर ही सक्रिय होती हैं।

## Android APK project

`android/` Android Studio में खोला जा सकने वाला WebView ऐप project है। यह प्रकाशित साइट को ऐप के अंदर दिखाता है, बाहरी links (जैसे YouTube) Android browser/app में खोलता है, पाठों को ऐप के offline cache में सेव करता है, bookmarks रखता है और खोले गए पाठों की प्रगति दिखाता है। Bookmarks और प्रगति उसी डिवाइस पर सेव रहते हैं। APK बनाने के लिए Android Studio में project sync करके **Build > Build APK(s)** चलाएँ। या GitHub पर `Build slevelcc Android APK` workflow चलाएँ; सफल build का debug APK Actions run के **Artifacts** में मिलेगा। यह debug APK परीक्षण/सीधे install के लिए है, Play Store release के लिए signed release build और package ID की पुष्टि अलग से करनी होगी।

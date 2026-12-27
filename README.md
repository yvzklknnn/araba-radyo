<p align="center"><img src="docs/logo.png" width="140" alt="Araba Radyosu logosu"></p>

# Araba Radyosu

Reklamsız, sade bir Türk radyosu uygulaması. Eski bir araba radyosu görünümünde.

## İndir

**[En son APK'yı indir](../../releases/latest)**: sayfadaki `ArabaRadyosu.apk` dosyasını telefona indirip açın.
İlk kurulumda telefon "bilinmeyen kaynaklardan yükleme" izni isteyebilir.

## Özellikler

- Türkiye'deki yüzlerce canlı radyo istasyonu (liste: herkese açık [Radio Browser](https://www.radio-browser.info) veritabanı)
- Arama: istasyon adı veya tür (pop, haber, arabesk, türkü…)
- Favoriler; ilk 8 favori radyonun **1–8 hafıza tuşlarına** atanır
- Telefon tutucuda yatay kullanım: solda radyo paneli, sağda istasyon listesi
- Ekran kapalıyken çalmaya devam eder; bildirimden, kilit ekranından, kulaklık ve Bluetooth tuşlarından kontrol
- Çalan şarkının adı (istasyon yayınlıyorsa)
- **Uyku zamanlayıcısı**: 15 dakika ile 2 saat arası
- **Radyo alarmı**: her gün seçilen saatte istasyonu çalarak uyandırır
- Üst bilgi çubuğu: solda konuma göre hava durumu, sıcaklık ve yer adı ([Open-Meteo](https://open-meteo.com)); ortada saat ve tarih; sağda dönen kutuda dolar, euro, BIST 100 ve gram altın
- Altta kayan yazı: Anadolu Ajansı gündem başlıkları (AA RSS)
- Araç ekranları (CarPlay/Android Auto üzerinden çalışan T-Box gibi Android kutular) için geniş ve alçak ekranda sıkı yerleşim
- Telefon görüşmesi gelince radyo tamamen susar ve ses kanalını görüşmeye bırakır; görüşme bitince kendiliğinden yeniden başlar
- **Ayarlar** sekmesi: hava durumu, saat, kurlar, haber kayan yazısı, frekans skalası, ana ekran tuşu ve ses dalgaları tek tek açılıp kapanır
- **5 arayüz teması**: Klasik, Gece Mavisi, Ahşap Retro, Spor Kırmızı, Modern Sade
- Uygulama açılınca ve araç / T-Box açılınca son istasyon kendiliğinden çalar; internet kopup gelince yayın kendiliğinden devam eder
- **Şimdi çalıyor** ekranı (LCD'ye dokunun): şarkı ve sanatçı adı, hareket eden ses dalgaları
- **YouTube** sekmesi: yazarak veya sesle şarkı arama, resmi YouTube oynatıcısında çalma, şarkı bitince sıradakine geçme (uygulama ekrandayken çalar; YouTube'un kendi reklamları gösterilir)
- Radyoda reklam yok, takip yok, hesap yok

## Derleme

Her `main` gönderiminde GitHub Actions APK'yı derler ve **Releases** sayfasına koyar.

Kendi bilgisayarınızda: Android Studio ile klasörü açın ve **Build › Build APK(s)** deyin.

Sürümler arasında güncelleme yapabilmek için APK hep aynı anahtarla imzalanmalı. Depo ayarlarında
(**Settings › Secrets and variables › Actions**) şu gizli değişkenler tanımlıysa derleme bu anahtarı kullanır:
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`. Tanımlı değilse geçici bir debug anahtarı kullanılır.

## YouTube API anahtarı nasıl alınır (bir kez, ücretsiz)

1. https://console.cloud.google.com adresine Google hesabınızla girin.
2. Üstten **Proje seç › Yeni proje** deyin, ad olarak `Araba Radyosu` yazıp oluşturun.
3. Soldaki menüden **API'ler ve Hizmetler › Kitaplık**'a girin, **YouTube Data API v3**'ü arayıp **Etkinleştir**'e basın.
4. **API'ler ve Hizmetler › Kimlik bilgileri › Kimlik bilgisi oluştur › API anahtarı** deyin. `AIza…` ile başlayan anahtar çıkar.
5. (Önerilir) Anahtara tıklayıp kısıtlayın:
   - **Uygulama kısıtlamaları › Android uygulamaları › Öğe ekle**
     - Paket adı: `com.arabaradyosu`
     - SHA-1: `E4:3F:C0:34:88:68:6E:D0:F8:1A:2F:EC:96:D9:CE:57:52:02:F7:7A`
   - **API kısıtlamaları › Anahtarı kısıtla › YouTube Data API v3**
6. Anahtarı uygulamada **YouTube** sekmesine (ya da **Ayarlar › YouTube**) yapıştırıp **Kaydet**'e basın.

Ücretsiz kota günde yaklaşık 100 aramaya yeter.

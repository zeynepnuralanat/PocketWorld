package com.pocketworld.app.data

import androidx.room.withTransaction
import com.pocketworld.app.data.db.AppDatabase
import com.pocketworld.app.data.model.Category
import com.pocketworld.app.data.model.FavoriteEntity
import com.pocketworld.app.data.model.PlaceEntity
import com.pocketworld.app.data.model.ReviewEntity
import com.pocketworld.app.data.model.UserEntity
import com.pocketworld.app.data.model.VisitEntity
import java.util.Calendar
import kotlin.random.Random

/**
 * Sample data, added on the first launch. All passwords are 123456.
 *
 * hedera is the admin, zeynepnur is the demo account on the login screen.
 */
object SeedData {

    const val DEMO_USERNAME = "zeynepnur"
    const val DEMO_PASSWORD = "123456"

    /** [visits] = number of visited places, for the explorer level */
    private data class SeedUser(
        val username: String,
        val displayName: String,
        val memberForDays: Int,
        val visits: Int,
        val isAdmin: Boolean = false
    )

    private val users = listOf(
        SeedUser("hedera", "Hedera Aşkar", 210, visits = 13, isAdmin = true),
        SeedUser("zeynepnur", "Zeynep Nur Alanat", 160, visits = 10),
        SeedUser("mert", "Mert Akyıldız", 142, visits = 15),
        SeedUser("yigit", "Yiğit Çakar", 95, visits = 6),
        SeedUser("gorkem", "Görkem Ege Akıncı", 118, visits = 9),
        SeedUser("kerem", "Mert Kerem Dalkılınç", 74, visits = 4),
        SeedUser("zeynepunver", "Zeynep Ünver", 151, visits = 17)
    )

    // Indexes in the users list
    private const val HEDERA = 0
    private const val ZEYNEP_NUR = 1
    private const val MERT = 2
    private const val YIGIT = 3
    private const val GORKEM = 4
    private const val KEREM = 5
    private const val ZEYNEP_UNVER = 6

    /** Sample users of older versions, replaced in [seedIfNeeded] */
    private val oldUsers = mapOf(
        "deniz" to "Deniz Aksoy", "elif" to "Elif Kaya", "mert" to "Mert Demir",
        "ada" to "Ada Yıldız", "kaan" to "Kaan Öztürk", "selin" to "Selin Arslan"
    )

    private data class SeedReview(val author: Int, val rating: Int, val text: String)

    private fun r(author: Int, rating: Int, text: String) = SeedReview(author, rating, text)

    /** [owner] and [savedBy] are indexes in the users list, [eventInDays] is counted from today. */
    private class Seed(
        val name: String,
        val category: Category,
        val lat: Double,
        val lng: Double,
        val address: String,
        val description: String,
        val open: Int = 9 * 60,
        val close: Int = 22 * 60,
        val phone: String? = null,
        val website: String? = null,
        val owner: Int,
        val savedBy: List<Int> = emptyList(),
        val eventInDays: Int? = null,
        val eventHour: Int = 20,
        val eventDurationHours: Int = 3,
        val reviews: List<SeedReview>
    )

    // Minutes of the day, h(8, 30) = 08:30
    private fun h(hour: Int, minute: Int = 0) = hour * 60 + minute
    private const val ALL_DAY_OPEN = 0
    private const val ALL_DAY_CLOSE = 24 * 60

    private val places = listOf(
        // Historic places
        Seed("Konak Saat Kulesi", Category.HISTORY, 38.41890, 27.12870,
            "Konak Meydanı, Konak / İzmir",
            "1901'de II. Abdülhamid'in tahta çıkışının 25. yılı için yapılan, İzmir'in simgesi olan saat kulesi. Meydanda güvercinler ve deniz manzarası eşliğinde kısa bir mola için ideal.",
            ALL_DAY_OPEN, ALL_DAY_CLOSE, owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER, ZEYNEP_NUR),
            reviews = listOf(
                r(ZEYNEP_UNVER, 5, "Şehrin simgesi. Sabah erken gidince meydan boş oluyor, işlemeleri rahatça inceleyebiliyorsunuz."),
                r(MERT, 4, "Meydan güzel ama hafta sonu çok kalabalık. Güvercinlere dikkat!"),
                r(HEDERA, 5, "İzmir'e gelen herkesin ilk durağı olmalı."))),
        Seed("Kemeraltı Çarşısı", Category.HISTORY, 38.41880, 27.13360,
            "Anafartalar Cd., Konak / İzmir",
            "Yüzyıllık hanları, dar sokakları, kahvecileri ve esnafıyla İzmir'in en canlı tarihi çarşısı. Kaybolmak için en güzel yer.",
            h(8), h(20), owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER, GORKEM),
            reviews = listOf(
                r(ZEYNEP_UNVER, 5, "Ana caddeden ayrılıp ara sokaklara girin; asıl tarih orada saklı."),
                r(GORKEM, 5, "Arkadaşlarla kaybolmak için birebir. Her köşede ayrı bir hikâye var."),
                r(KEREM, 3, "Güzel ama hafta sonu yürümek neredeyse imkânsız."))),
        Seed("Kızlarağası Hanı", Category.HISTORY, 38.41960, 27.13520,
            "Kemeraltı, 902. Sk., Konak / İzmir",
            "1744'te inşa edilen Osmanlı hanı. Avlusunda Türk kahvesi içip el sanatları dükkanlarını gezebilirsiniz.",
            h(9), h(19), owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER, ZEYNEP_NUR),
            reviews = listOf(
                r(ZEYNEP_NUR, 5, "El sanatları dükkanları küçük birer galeri gibi. Avluda kahve molası şart."),
                r(ZEYNEP_UNVER, 5, "Osmanlı han mimarisinin İzmir'deki en güzel örneklerinden. Üst katı da mutlaka gezin."))),
        Seed("Tarihi Asansör", Category.HISTORY, 38.40730, 27.12150,
            "Mithatpaşa Cd., Karataş, Konak / İzmir",
            "1907'de Karataş ile Halil Rıfat Paşa caddesini bağlamak için yapılan asansör. Terasından körfez manzarası muhteşem.",
            h(8), h(23), owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER, MERT, HEDERA),
            reviews = listOf(
                r(ZEYNEP_UNVER, 5, "Dario Moreno Sokağı'ndan yürüyerek gelin, sokağın kendisi de ayrı bir tarih."),
                r(YIGIT, 4, "Dario Moreno'nun sokağı diye gittim, manzarası da bonus oldu."),
                r(HEDERA, 5, "Gün batımında terastan körfezi izlemek harika."))),
        Seed("Kadifekale", Category.HISTORY, 38.41360, 27.14760,
            "Kadifekale Mah., Konak / İzmir",
            "Pagos Tepesi üzerindeki antik kale. Gün batımında bütün körfezi tepeden izlemek için şehrin en iyi noktalarından biri.",
            ALL_DAY_OPEN, ALL_DAY_CLOSE, owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER),
            reviews = listOf(
                r(MERT, 4, "Tepeden manzara çok iyi, çıkış biraz yorucu ama değiyor."),
                r(ZEYNEP_UNVER, 4, "Sur kalıntıları etkileyici, bilgilendirme tabelaları daha fazla olabilirdi."))),
        Seed("Smyrna Agorası", Category.HISTORY, 38.41880, 27.13950,
            "Agora Mah., 816. Sk., Konak / İzmir",
            "Roma dönemine ait, dünyanın en iyi korunmuş kent agoralarından biri. Bazilika bodrumundaki kemerler mutlaka görülmeli.",
            h(8, 30), h(19), owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER, ZEYNEP_NUR),
            reviews = listOf(
                r(ZEYNEP_UNVER, 5, "Bodrum kattaki kemerler ve antik duvar yazıları inanılmaz. En az bir saat ayırın."),
                r(ZEYNEP_NUR, 5, "Kemerlerin arasındaki ışık fotoğraf için muhteşem."),
                r(GORKEM, 4, "Şehrin ortasında bu kadar iyi korunmuş bir yer olması şaşırtıcı."))),
        Seed("İzmir Arkeoloji Müzesi", Category.HISTORY, 38.41420, 27.12930,
            "Bahribaba Parkı, Konak / İzmir",
            "Bölgedeki antik kentlerden çıkarılan heykel, mozaik ve sikke koleksiyonlarıyla bölgenin en önemli müzelerinden biri.",
            h(8, 30), h(18, 30), owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER),
            reviews = listOf(
                r(ZEYNEP_NUR, 4, "Heykel salonu çok etkileyici, eskiz defterimi yanıma aldığıma sevindim."),
                r(ZEYNEP_UNVER, 5, "Önce burayı, sonra Agora'yı gezin; her şey yerine oturuyor."),
                r(HEDERA, 4, "Koleksiyon zengin, sakin bir müze."))),
        Seed("Alsancak Garı", Category.HISTORY, 38.43920, 27.14810,
            "Ziya Gökalp Blv., Alsancak, Konak / İzmir",
            "1858'de hizmete açılan, Türkiye'nin en eski tren garlarından biri. Taş binası ve saat kulesiyle demiryolu tarihinin canlı bir parçası.",
            h(5, 30), h(24), owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER),
            reviews = listOf(
                r(ZEYNEP_UNVER, 5, "Tren beklerken bile tarih kokuyor. Saat kulesine mutlaka bakın."),
                r(KEREM, 4, "Her gün önünden geçiyordum, hikâyesini öğrenince daha çok sevdim."))),

        // Nature
        Seed("Kordon Yürüyüş Yolu", Category.NATURE, 38.43750, 27.14000,
            "Atatürk Cd., Alsancak, Konak / İzmir",
            "Denizin hemen kıyısında uzanan çimenlik ve yürüyüş yolu. Akşamüstü gün batımını izlemek isteyen herkes burada buluşur.",
            ALL_DAY_OPEN, ALL_DAY_CLOSE, owner = MERT, savedBy = listOf(MERT, GORKEM, HEDERA),
            reviews = listOf(
                r(MERT, 5, "Sabah koşusu için şehrin en iyi rotası. Deniz havası yetiyor."),
                r(GORKEM, 5, "Çimlere otur, sohbet et, güneşi batır. Bizim ekibin klasik buluşma yeri."),
                r(YIGIT, 4, "Akşamları gitar çalan birileri mutlaka oluyor, ortam çok güzel."),
                r(HEDERA, 4, "Akşamüstü kalabalık ama yine de vazgeçilmez."))),
        Seed("Kültürpark", Category.NATURE, 38.42900, 27.14500,
            "Şair Eşref Blv., Konak / İzmir",
            "Şehrin ortasında büyük bir yeşil alan. Göleti, ağaçlı yolları ve açıkhava tiyatrosuyla hem yürüyüş hem etkinlik için uygun.",
            h(6), h(23), owner = MERT, savedBy = listOf(MERT, YIGIT),
            reviews = listOf(
                r(MERT, 5, "Şehrin ortasında nefes aldıran bir yer. Ağaçların arasında yürümek çok iyi geliyor."),
                r(YIGIT, 5, "Açıkhava tiyatrosundaki konserlerin yeri bende ayrı."),
                r(ZEYNEP_NUR, 4, "Yürüyüşü sergi gezisiyle birleştirmek için ideal."))),
        Seed("Bostanlı Sahili", Category.NATURE, 38.45600, 27.09600,
            "Cemal Gürsel Cd., Bostanlı, Karşıyaka / İzmir",
            "Bisiklet yolu, seyir iskelesi ve geniş çimenleriyle Karşıyaka'nın sevilen sahili. Gün batımı burada başka güzel.",
            ALL_DAY_OPEN, ALL_DAY_CLOSE, owner = MERT, savedBy = listOf(MERT, GORKEM),
            reviews = listOf(
                r(MERT, 5, "Bisikletle baştan sona gidin, gün batımına denk getirin."),
                r(GORKEM, 5, "Gün batımı terası arkadaş buluşmaları için tasarlanmış gibi."),
                r(ZEYNEP_UNVER, 4, "Huzurlu ve temiz. Rüzgârlı günlerde kalın giyinin."))),
        Seed("Sasalı Doğal Yaşam Parkı", Category.NATURE, 38.49800, 27.02500,
            "Sasalı, Çiğli / İzmir",
            "Yüzlerce hayvan türünün doğal ortamına benzer alanlarda yaşadığı geniş park. Hafta sonu kaçamağı için ideal.",
            h(9), h(17), owner = MERT, savedBy = listOf(MERT),
            reviews = listOf(
                r(MERT, 4, "Alan çok geniş, yarım gün ayırın. Yakındaki Kuş Cenneti'ne de uğrayın."),
                r(HEDERA, 4, "Ailecek gitmek için güzel. Yazın öğle sıcağına kalmayın."))),
        Seed("Homeros Vadisi", Category.NATURE, 38.49000, 27.23500,
            "Kavaklıdere, Bornova / İzmir",
            "Bornova'nın hemen yanında, şelalesi ve yürüyüş parkurlarıyla şehirden kaçmak isteyenlerin vadisi.",
            ALL_DAY_OPEN, ALL_DAY_CLOSE, owner = MERT, savedBy = listOf(MERT, KEREM),
            reviews = listOf(
                r(MERT, 5, "Kampüse bu kadar yakın bir doğa kaçamağı olduğuna inanamadım. İlkbaharda mutlaka gidin."),
                r(KEREM, 4, "Final haftası kafa boşaltmak için ekipçe gittik, çok iyi geldi."),
                r(ZEYNEP_UNVER, 5, "Homeros'un adını taşıması bile gitmek için yeterli bir sebep."))),
        Seed("Yamanlar Karagöl", Category.NATURE, 38.55720, 27.21720,
            "Yamanlar Dağı, Menemen / İzmir",
            "Yamanlar Dağı'nda, çam ormanlarının ortasında küçük bir krater gölü. Piknik ve doğa yürüyüşü için serin bir kaçış.",
            h(8), h(20), owner = MERT, savedBy = listOf(MERT, GORKEM),
            reviews = listOf(
                r(MERT, 5, "Sonbaharda renkler büyüleyici. Göl çevresini yürümeden dönmeyin."),
                r(ZEYNEP_NUR, 5, "Gölün yansıması tablo gibi. Suluboya setimle geri geleceğim."),
                r(GORKEM, 4, "Piknik için süper, sadece yolu biraz virajlı."))),
        Seed("İnciraltı Kent Ormanı", Category.NATURE, 38.40900, 27.03400,
            "İnciraltı, Balçova / İzmir",
            "Deniz kıyısında yürüyüş ve bisiklet yolları, geniş çimenlikleri olan kent ormanı. Kuş gözlemi için de güzel bir nokta.",
            h(6), h(24), owner = MERT, savedBy = listOf(MERT),
            reviews = listOf(
                r(MERT, 5, "Kuş sesleri eşliğinde koşmak isteyenlere. Dürbününüz varsa getirin."),
                r(HEDERA, 5, "Hem orman hem deniz bir arada, hafta içi çok sakin."))),
        Seed("Bornova Küçükpark", Category.NATURE, 38.46700, 27.21800,
            "Kazım Dirik Mah., Bornova / İzmir",
            "Bornova merkezde öğrencilerin buluşma noktası. Etrafı kafeler ve tarihi Levanten köşkleriyle çevrili.",
            ALL_DAY_OPEN, ALL_DAY_CLOSE, owner = GORKEM, savedBy = listOf(GORKEM),
            reviews = listOf(
                r(GORKEM, 5, "\"Nerede buluşalım?\" sorusunun değişmeyen cevabı."),
                r(YIGIT, 4, "Etraftaki mekanlarda canlı müzik bulmak kolay."),
                r(MERT, 3, "Park küçük, yeşil alan az ama çevresi çok hareketli."))),

        // Cafes
        Seed("Limon Ağacı Kahve", Category.CAFE, 38.43550, 27.14200,
            "1453. Sk. No:12, Alsancak / İzmir",
            "Bahçesinde gerçekten limon ağacı olan küçük, sakin bir kahveci. Filtre kahveleri ve ev yapımı limonatası çok sevilir.",
            h(8), h(23), phone = "+902324000101", owner = ZEYNEP_NUR, savedBy = listOf(ZEYNEP_NUR, MERT),
            reviews = listOf(
                r(ZEYNEP_NUR, 5, "Sergi sonrası notlarımı burada yazıyorum. Duvarlarında yerel sanatçıların işleri asılı."),
                r(MERT, 5, "Limon ağacının altında kahve içmek ayrı bir keyif."),
                r(KEREM, 4, "Kahve çok iyi, priz bulmak biraz zor."))),
        Seed("Mavi Kapı Fırın & Kahve", Category.CAFE, 38.46550, 27.22000,
            "Mustafa Kemal Cd. No:44, Bornova / İzmir",
            "Sabah erkenden taze ekşi mayalı ekmek ve kruvasan. Kampüse gitmeden önce kahvaltı için öğrencilerin favorisi.",
            h(7), h(21), phone = "+902324000102", owner = HEDERA, savedBy = listOf(HEDERA, KEREM),
            reviews = listOf(
                r(KEREM, 5, "Sabah 8 dersinden önce kruvasan ve filtre kahve hayat kurtarıyor."),
                r(ZEYNEP_NUR, 4, "Mavi kapısı kadar kruvasanı da güzel."))),
        Seed("Lodos Kahve Laboratuvarı", Category.CAFE, 38.45800, 27.11500,
            "Karşıyaka Çarşı, 1717. Sk. No:3 / İzmir",
            "Kendi çekirdeklerini kavuran nitelikli kahve dükkânı. Barista ile sohbet ederek yeni demleme yöntemleri denemek mümkün.",
            h(9), h(22), phone = "+902324000103", website = "https://example.com/lodos", owner = YIGIT, savedBy = listOf(YIGIT),
            reviews = listOf(
                r(YIGIT, 5, "Kahve kadar çaldıkları plaklar da özenle seçilmiş."),
                r(KEREM, 4, "Baristalar işini biliyor, V60 önerileri çok iyiydi."),
                r(HEDERA, 3, "Lezzetli ama fiyatlar biraz yüksek."))),
        Seed("Ada Çay Bahçesi", Category.CAFE, 38.39900, 27.08500,
            "Mithatpaşa Cd., Göztepe / İzmir",
            "Deniz kenarında ince belli bardakta çay ve tost. Göztepe sahilinde gün batımında masa bulmak zor.",
            h(7), h(24), owner = GORKEM, savedBy = listOf(GORKEM),
            reviews = listOf(
                r(GORKEM, 5, "Kalabalık gruplar için masaları birleştiriyorlar. Çay, tavla, sohbet!"),
                r(ZEYNEP_UNVER, 4, "Eski İzmir havasını hâlâ koruyan nadir yerlerden."))),
        Seed("Kumru & Kahve Durağı", Category.CAFE, 38.43880, 27.14950,
            "Alsancak Gar karşısı / İzmir",
            "Tren saatini beklerken kahve ve İzmir'e özgü kumru. Hızlı, samimi ve ekonomik.",
            h(6, 30), h(23), owner = HEDERA, savedBy = listOf(HEDERA),
            reviews = listOf(
                r(YIGIT, 4, "Konser çıkışı acıkınca imdadımıza yetişti."),
                r(ZEYNEP_UNVER, 4, "Tarihi garı seyrederek kumru yemek güzel."))),

        // Workspaces
        Seed("Ege Üni. Merkez Kütüphane", Category.WORK, 38.45550, 27.22900,
            "Ege Üniversitesi Kampüsü, Bornova / İzmir",
            "Sınav dönemlerinin vazgeçilmezi. Sessiz çalışma salonları, grup çalışma odaları ve hızlı internet.",
            h(8), h(23, 30), website = "https://kutuphane.ege.edu.tr", owner = KEREM, savedBy = listOf(KEREM, ZEYNEP_NUR, ZEYNEP_UNVER),
            reviews = listOf(
                r(KEREM, 5, "Projenin yarısını burada yazdık. Grup odalarını önceden ayırtın."),
                r(ZEYNEP_NUR, 4, "Sessiz ve düzenli. Sınav haftası sabah erken gelmek şart."),
                r(ZEYNEP_UNVER, 5, "Tarih rafları beklediğimden çok daha zengin."),
                r(MERT, 3, "Final döneminde yer bulmak neredeyse imkânsız."))),
        Seed("Atölye 35 Ortak Çalışma", Category.WORK, 38.43450, 27.14450,
            "Kıbrıs Şehitleri Cd. No:88 K:2, Alsancak / İzmir",
            "Günlük masa kiralanabilen, priz ve internet sorunu olmayan ortak çalışma alanı. Kahve sınırsız.",
            h(9), h(21), phone = "+902324000104", website = "https://example.com/atolye35", owner = KEREM, savedBy = listOf(KEREM),
            reviews = listOf(
                r(KEREM, 5, "İnternet hızlı, priz bol, kahve sınırsız. Yazılımcı daha ne ister?"),
                r(HEDERA, 4, "Toplantı odası kullanışlı, günlük ücreti makul."))),
        Seed("Sessiz Kat Kitap Kafe", Category.WORK, 38.46000, 27.11000,
            "Girne Blv. No:120, Karşıyaka / İzmir",
            "Üst katı tamamen sessiz çalışma alanı olan kitap kafe. Ders çalışmak için uzun süre oturmak sorun değil.",
            h(9), h(24), owner = KEREM, savedBy = listOf(KEREM, ZEYNEP_UNVER),
            reviews = listOf(
                r(ZEYNEP_UNVER, 5, "Tarih kitapları rafı için bile gidilir."),
                r(KEREM, 4, "Üst kat gerçekten sessiz, odaklanmak kolay."),
                r(GORKEM, 3, "Çalışmak için iyi ama sohbet için alt kata inmek gerekiyor."))),
        Seed("Kampüs Ortak Çalışma Alanı", Category.WORK, 38.46000, 27.22500,
            "Ege Üniversitesi Teknopark yanı, Bornova / İzmir",
            "Öğrenci projeleri ve hackathon hazırlıkları için masalar, beyaz tahtalar ve toplantı odaları.",
            h(8), h(22), owner = KEREM, savedBy = listOf(KEREM),
            reviews = listOf(
                r(KEREM, 5, "Beyaz tahta, geniş masa, hızlı internet: hackathon hazırlığı için tek adres."),
                r(YIGIT, 4, "Grup ödevi için çok rahattı, kahve makinesi arada bozuluyor."))),

        // Food
        Seed("Kemeraltı Boyozcusu", Category.FOOD, 38.41800, 27.13100,
            "Kemeraltı, Kestanepazarı / İzmir",
            "Sabahın erken saatinde fırından yeni çıkmış boyoz, yanında haşlanmış yumurta ve çay. Tam bir İzmir kahvaltısı.",
            h(6), h(14), owner = HEDERA, savedBy = listOf(HEDERA, ZEYNEP_UNVER),
            reviews = listOf(
                r(ZEYNEP_UNVER, 5, "Kemeraltı turuna boyozla başlamak gelenek oldu."),
                r(MERT, 5, "Sıcacık ve çıtır. Sabah 7'de gidin, öğlene kalmıyor."),
                r(GORKEM, 4, "Şehir dışından gelen herkesi buraya getiriyorum."))),
        Seed("Midye & Gün Batımı", Category.FOOD, 38.45700, 27.09400,
            "Bostanlı İskelesi yanı, Karşıyaka / İzmir",
            "Sahilde midye dolma ve balık dürüm. Akşam güneşi denize batarken yemek ayrı bir keyif.",
            h(12), h(26), owner = GORKEM, savedBy = listOf(GORKEM, YIGIT),
            reviews = listOf(
                r(GORKEM, 5, "Kim daha çok midye yer yarışması yaptık, kazanan belli değil."),
                r(YIGIT, 4, "Gece geç saate kadar açık olması büyük artı."))),
        Seed("Bornova Kumrucusu", Category.FOOD, 38.46650, 27.21650,
            "Bornova Merkez, Ankara Cd. / İzmir",
            "Kampüsten çıkınca hızlıca karın doyurmak için öğrencilerin uğrak yeri. Kumru ve ayran klasik.",
            h(10), h(25), owner = HEDERA, savedBy = listOf(KEREM),
            reviews = listOf(
                r(KEREM, 5, "Gece kod yazarken en büyük destekçimiz. Porsiyonlar doyurucu."),
                r(MERT, 4, "Öğrenci dostu fiyat, hızlı servis."))),
        Seed("Alsancak Ege Mutfağı", Category.FOOD, 38.43650, 27.14300,
            "1482. Sk. No:7, Alsancak / İzmir",
            "Zeytinyağlılar, ot yemekleri ve deniz ürünleriyle Ege mutfağını modern sunan küçük bir restoran.",
            h(12), h(24), phone = "+902324000105", owner = HEDERA, savedBy = listOf(HEDERA, ZEYNEP_NUR),
            reviews = listOf(
                r(ZEYNEP_NUR, 5, "Tabaklar o kadar özenli ki yemeye kıyamadım."),
                r(MERT, 4, "Ot yemekleri çok taze, deniz börülcesini deneyin."),
                r(ZEYNEP_UNVER, 4, "Lezzet harika, hafta sonu rezervasyon şart."))),

        // Concerts
        Seed("Ege Caz Gecesi", Category.CONCERT, 38.39460, 27.07170,
            "Ahmed Adnan Saygun Sanat Merkezi, Güzelyalı / İzmir",
            "Ege'nin genç caz müzisyenlerinin sahne aldığı akustik bir gece. Kontrbas, piyano ve saksafon üçlüsü.",
            h(19), h(23), website = "https://example.com/egecaz", owner = YIGIT, savedBy = listOf(YIGIT, ZEYNEP_NUR, HEDERA),
            eventInDays = 3, eventHour = 20,
            reviews = listOf(
                r(YIGIT, 5, "Geçen seneki gece müthişti. Salonun akustiği Türkiye'nin en iyilerinden, biletimi aldım!"),
                r(ZEYNEP_NUR, 5, "Caz ve sahne ışıkları... Geçen sefer çıkışta bir süre konuşamadık."),
                r(HEDERA, 4, "Erken gidin, otopark çabuk doluyor."))),
        Seed("Kampüs Rock Festivali", Category.CONCERT, 38.45750, 27.23100,
            "Ege Üniversitesi Açıkhava, Bornova / İzmir",
            "Üniversite gruplarının sahne aldığı, gün boyu süren öğrenci rock festivali. Giriş ücretsiz.",
            h(14), h(23), owner = YIGIT, savedBy = listOf(YIGIT, GORKEM, KEREM),
            eventInDays = 6, eventHour = 16, eventDurationHours = 7,
            reviews = listOf(
                r(YIGIT, 5, "Bu sene bizim grup da sahnede! Ön sıraya bekliyorum."),
                r(GORKEM, 5, "Kampüsün en eğlenceli günü, geçen yıl sesim kısılmıştı."),
                r(KEREM, 4, "Giriş ücretsiz olması harika, su getirmeyi unutmayın."))),
        Seed("Kordon Akustik Seansları", Category.CONCERT, 38.44100, 27.14200,
            "Alsancak Kordon, Gündoğdu Meydanı yakını / İzmir",
            "Gün batımında deniz kenarında akustik gitar ve vokal performansları. Yanınıza minder getirin.",
            h(17), h(21), owner = YIGIT, savedBy = listOf(YIGIT, MERT),
            eventInDays = 1, eventHour = 18,
            reviews = listOf(
                r(YIGIT, 5, "Minderini kap gel. Son şarkıda herkes birlikte söylüyor."),
                r(MERT, 5, "Deniz, gün batımı ve akustik gitar. Daha iyisi yok."))),
        Seed("Yerli Sahne: İndie Gecesi", Category.CONCERT, 38.43620, 27.14520,
            "Kıbrıs Şehitleri Cd., Alsancak / İzmir",
            "İzmirli üç bağımsız grubun arka arkaya sahne aldığı küçük salon konseri. Kapılar 20:00'de açılıyor.",
            h(20), h(24), owner = YIGIT, savedBy = listOf(YIGIT),
            eventInDays = 9, eventHour = 21,
            reviews = listOf(
                r(YIGIT, 5, "Yeni grup keşfetmek isteyenler kaçırmasın, ilk grubun canlı performansı çok sağlam."),
                r(GORKEM, 4, "Küçük salon, samimi ortam. Kalabalık gidiyoruz, katılmak isteyen yazsın."))),

        // Exhibitions and galleries
        Seed("Arkas Sanat Merkezi", Category.EXHIBITION, 38.43210, 27.13680,
            "1380. Sk. No:1, Alsancak, Konak / İzmir",
            "Kordon'da, 1906'da tamamlanan eski Fransız konsolosluk binasında 2011'de açılan sanat merkezi. Dönemsel sergilere ev sahipliği yapıyor.",
            h(10), h(18), owner = ZEYNEP_NUR, savedBy = listOf(ZEYNEP_NUR, ZEYNEP_UNVER),
            reviews = listOf(
                r(ZEYNEP_NUR, 5, "Şehirde en sevdiğim sergi mekanı. Her sergi değiştiğinde yeniden gidiyorum."),
                r(ZEYNEP_UNVER, 5, "Binanın tarihi bile tek başına gezilmeye değer."),
                r(YIGIT, 4, "Resimden pek anlamam ama atmosferi çok etkileyiciydi."))),
        Seed("Liman Işıkları Fotoğraf Sergisi", Category.EXHIBITION, 38.44300, 27.14300,
            "Kordon Sanat Galerisi, Alsancak / İzmir",
            "İzmir limanının 1950'lerden bugüne değişimini anlatan arşiv fotoğrafları ve yeni çekimler.",
            h(10), h(19), owner = ZEYNEP_NUR, savedBy = listOf(ZEYNEP_NUR, ZEYNEP_UNVER),
            eventInDays = -1, eventHour = 10, eventDurationHours = 24 * 14,
            reviews = listOf(
                r(ZEYNEP_NUR, 5, "Siyah beyaz liman kareleri çok güçlü. Üçüncü salonu atlamayın."),
                r(ZEYNEP_UNVER, 5, "1950'lerin İzmir'ini görmek çok duygulandırdı."),
                r(HEDERA, 4, "Küçük ama özenli bir sergi."))),
        Seed("Dijital Ege: Yeni Medya Sergisi", Category.EXHIBITION, 38.42700, 27.14700,
            "Kültürpark İzmir Sanat Merkezi / İzmir",
            "Projeksiyon haritalama, etkileşimli enstalasyonlar ve yapay zekâ ile üretilen işlerden oluşan sergi.",
            h(10), h(20), owner = ZEYNEP_NUR, savedBy = listOf(ZEYNEP_NUR, KEREM),
            eventInDays = 10, eventHour = 11, eventDurationHours = 24 * 21,
            reviews = listOf(
                r(ZEYNEP_NUR, 5, "Açılış gününü takvime ekledim. Etkileşimli işler için sabırsızlanıyorum."),
                r(KEREM, 5, "Kod ile sanatın buluştuğu iş görmek isteyenler burada toplansın."))),
        Seed("Genç Ressamlar Karma Sergisi", Category.EXHIBITION, 38.43380, 27.14080,
            "Cumhuriyet Blv., Alsancak / İzmir",
            "Güzel sanatlar öğrencilerinin yağlıboya, suluboya ve baskı işlerinden oluşan karma sergi. Sanatçılarla tanışma imkânı var.",
            h(11), h(19), owner = ZEYNEP_NUR, savedBy = listOf(ZEYNEP_NUR),
            eventInDays = 5, eventHour = 14, eventDurationHours = 24 * 10,
            reviews = listOf(
                r(ZEYNEP_NUR, 5, "Katılan arkadaşların işlerini atölyede gördüm, renkler harika. Açılışta görüşelim!"),
                r(GORKEM, 4, "Açılış kokteyli bahane, sohbet şahane. Geliyoruz."))),
        Seed("Gece Müzede: Antik Smyrna", Category.EXHIBITION, 38.41420, 27.12950,
            "İzmir Arkeoloji Müzesi, Bahribaba / İzmir",
            "Müzenin gece açık olduğu özel etkinlik: rehberli tur ve antik heykeller üzerine projeksiyon gösterisi.",
            h(19), h(23), owner = ZEYNEP_UNVER, savedBy = listOf(ZEYNEP_UNVER, ZEYNEP_NUR),
            eventInDays = 4, eventHour = 19, eventDurationHours = 4,
            reviews = listOf(
                r(ZEYNEP_UNVER, 5, "Geçen seneki rehberli tur çok bilgilendiriciydi, bu sene de kaçırmam."),
                r(ZEYNEP_NUR, 5, "Heykellerin üzerindeki ışık gösterisi büyüleyiciydi."))),

        // Social events
        Seed("Kutu Oyunu Gecesi", Category.CAFE, 38.43480, 27.14310,
            "1469. Sk., Alsancak / İzmir",
            "Tek başına gelenlerin de masalara dağıtıldığı kutu oyunu gecesi. Oyunları bilmenize gerek yok, anlatan var.",
            h(19), h(24), owner = GORKEM, savedBy = listOf(GORKEM, KEREM),
            eventInDays = 2, eventHour = 19, eventDurationHours = 4,
            reviews = listOf(
                r(GORKEM, 5, "Tek gelip beş arkadaşla ayrıldığım etkinlik. Bu hafta masaları ben ayarlıyorum!"),
                r(KEREM, 4, "Strateji oyunları masası çok çekişmeli geçiyor."),
                r(ZEYNEP_NUR, 4, "Çekinerek gitmiştim, çok eğlendim."))),
        Seed("Dil Değişim Buluşması", Category.CAFE, 38.46610, 27.21880,
            "Küçükpark çevresi, Bornova / İzmir",
            "Erasmus öğrencileriyle İngilizce, İspanyolca ve Türkçe sohbet masaları. Katılım ücretsiz.",
            h(18), h(22), owner = GORKEM, savedBy = listOf(GORKEM),
            eventInDays = 4, eventHour = 18,
            reviews = listOf(
                r(GORKEM, 5, "Her hafta yeni bir ülkeden biriyle tanışıyorum."),
                r(ZEYNEP_UNVER, 4, "Konuşma pratiği için çok faydalı, ortam rahat."))),
        Seed("Sahil Temizliği ve Piknik", Category.NATURE, 38.45480, 27.09750,
            "Bostanlı Sahili, Karşıyaka / İzmir",
            "Bir saat sahil temizliği, ardından herkesin getirdiklerini paylaştığı piknik. Eldiven ve poşetler hazır.",
            h(10), h(15), owner = GORKEM, savedBy = listOf(GORKEM, MERT),
            eventInDays = 7, eventHour = 10, eventDurationHours = 4,
            reviews = listOf(
                r(MERT, 5, "Hem doğaya faydamız oluyor hem yeni insanlar tanıyoruz. Geçen ay 12 poşet topladık!"),
                r(GORKEM, 5, "Pikniğe kısır getiriyorum, gerisi sizde."),
                r(HEDERA, 5, "Çok güzel bir girişim, emeği geçenlere teşekkürler."))),

        // Hackathons and work events
        Seed("Ege Hackathon 48", Category.WORK, 38.45880, 27.22700,
            "Ege Üniversitesi Kampüsü, Bornova / İzmir",
            "48 saatlik takım yarışması: fikirden çalışan prototipe. Mentorlar, yemek ve bol kahve dahil.",
            ALL_DAY_OPEN, ALL_DAY_CLOSE, website = "https://example.com/egehackathon", owner = KEREM, savedBy = listOf(KEREM, YIGIT),
            eventInDays = 8, eventHour = 9, eventDurationHours = 48,
            reviews = listOf(
                r(KEREM, 5, "Geçen yıl uykusuz ama finaldeydik. Takımda bir tasarımcı eksik, yazın!"),
                r(ZEYNEP_NUR, 4, "Tasarımcı olarak katılmıştım, mentorlar çok ilgiliydi."),
                r(HEDERA, 5, "Organizasyon çok düzenli, öğrencilere kesinlikle öneririm."))),
        Seed("Mobil Geliştirici Buluşması", Category.WORK, 38.43440, 27.14460,
            "Atölye 35, Kıbrıs Şehitleri Cd., Alsancak / İzmir",
            "Kotlin, Android ve mobil tasarım üzerine kısa konuşmalar, ardından tanışma ve soru-cevap.",
            h(18), h(22), owner = KEREM, savedBy = listOf(KEREM),
            eventInDays = 5, eventHour = 18,
            reviews = listOf(
                r(KEREM, 5, "Geçen ayki Jetpack konuşması çok iyiydi. Bu ay kısa bir sunum da ben yapıyorum."),
                r(MERT, 4, "Yeni başlayanlara da hitap ediyor, çekinmeyin."))),
        Seed("Kariyer ve Girişimcilik Günü", Category.WORK, 38.45690, 27.22520,
            "Ege Üniversitesi Kültür Merkezi, Bornova / İzmir",
            "Şirket standları, özgeçmiş danışmanlığı ve genç girişimcilerin deneyim paylaşımları.",
            h(10), h(17), owner = KEREM, savedBy = listOf(KEREM, HEDERA),
            eventInDays = 12, eventHour = 10, eventDurationHours = 7,
            reviews = listOf(
                r(KEREM, 5, "Geçen sene staj yerimi burada buldum. Özgeçmişinizin çıktısını getirin."),
                r(GORKEM, 4, "Yeni insanlarla tanışmak için de güzel bir ortam.")))
    )

    /**
     * Adds the sample data in one transaction.
     * If there is no admin, the database is empty or from an older version. In that case
     * the old sample users are replaced but the places added by the user are kept.
     */
    suspend fun seedIfNeeded(db: AppDatabase) = db.withTransaction {
        if (db.userDao().adminCount() == 0) seed(db)
        else renewPastEvents(db)
    }

    private suspend fun seed(db: AppDatabase) {
        // Rename the old sample users so their usernames are free
        val oldIds = oldUsers.mapNotNull { (username, displayName) ->
            db.userDao().findByUsername(username)?.takeIf { it.displayName == displayName }?.id
        }
        oldIds.forEach { db.userDao().rename(it, "old:$it") }

        val now = System.currentTimeMillis()
        val userIds = users.map { u ->
            val existing = db.userDao().findByUsername(u.username)
            if (existing != null) {
                // Somebody already registered with this username, keep that account
                if (u.isAdmin) db.userDao().makeAdmin(existing.id)
                existing.id
            } else {
                val salt = PasswordHasher.newSalt()
                db.userDao().insert(
                    UserEntity(
                        username = u.username,
                        displayName = u.displayName,
                        passwordHash = PasswordHasher.hash(DEMO_PASSWORD, salt),
                        salt = salt,
                        createdAt = now - u.memberForDays * DAY,
                        isAdmin = u.isAdmin
                    )
                )
            }
        }

        // Places from older versions are updated with the same id, so their reviews and favorites stay
        val oldPlaces = oldIds.flatMap { db.placeDao().getOwned(it) }
        val placeIds = places.mapIndexed { index, s ->
            val (start, end) = eventTimes(s)
            val old = oldPlaces.firstOrNull { it.name == s.name }
            val entity = PlaceEntity(
                id = old?.id ?: 0L,
                name = s.name,
                category = s.category.name,
                description = s.description,
                latitude = s.lat,
                longitude = s.lng,
                address = s.address,
                phone = s.phone,
                website = s.website,
                openMinute = s.open,
                closeMinute = s.close,
                eventStart = start,
                eventEnd = end,
                ownerId = userIds[s.owner],
                // Different dates for the "newest" order, 17 mixes the categories
                createdAt = now - 5 * DAY - (index * 17 % places.size) * 7 * HOUR
            )
            if (old != null) { db.placeDao().update(entity); old.id } else db.placeDao().insert(entity)
        }
        // Places added with an old sample account go to the demo account
        val demoId = userIds[users.indexOfFirst { it.username == DEMO_USERNAME }]
        oldIds.forEach { db.placeDao().changeOwner(it, demoId) }
        oldIds.forEach { db.userDao().delete(it) }

        // Fixed seed, same result on every install
        val random = Random(35)
        db.reviewDao().insertAll(places.flatMapIndexed { i, s ->
            s.reviews.mapIndexed { k, review ->
                ReviewEntity(
                    placeId = placeIds[i],
                    userId = userIds[review.author],
                    rating = review.rating,
                    comment = review.text,
                    createdAt = now - (k * 26 + 1 + random.nextInt(24)) * HOUR
                )
            }
        })

        db.favoriteDao().insertAll(places.flatMapIndexed { i, s ->
            s.savedBy.map { FavoriteEntity(userIds[it], placeIds[i]) }
        })

        // Visits for the explorer level, without events
        db.visitDao().insertAll(users.flatMapIndexed { userIndex, user ->
            places.indices
                .filter { i ->
                    val s = places[i]
                    s.eventInDays == null && (s.owner == userIndex || s.reviews.any { it.author == userIndex })
                }
                .take(user.visits)
                .map { VisitEntity(userIds[userIndex], placeIds[it]) }
        })
    }

    /** null for normal places */
    private fun eventTimes(s: Seed): Pair<Long?, Long?> {
        val days = s.eventInDays ?: return null to null
        val start = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, s.eventHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return start to start + s.eventDurationHours * HOUR
    }

    /** Moves finished sample events to a new date. Events added by users are not changed. */
    private suspend fun renewPastEvents(db: AppDatabase) {
        val now = System.currentTimeMillis()
        places.filter { it.eventInDays != null }.forEach { s ->
            val ownerId = db.userDao().findByUsername(users[s.owner].username)?.id ?: return@forEach
            db.placeDao().getOwned(ownerId)
                .filter { it.name == s.name && (it.eventEnd ?: Long.MAX_VALUE) < now }
                .forEach { place ->
                    val (start, end) = eventTimes(s)
                    db.placeDao().update(place.copy(eventStart = start, eventEnd = end))
                }
        }
    }

    private const val HOUR = 60L * 60 * 1000
    private const val DAY = 24 * HOUR
}

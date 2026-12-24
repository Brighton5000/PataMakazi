package com.example.model

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

object TanzaniaData {
    val regionsWithDistricts: Map<String, List<String>> = linkedMapOf(
        "Dar es Salaam" to listOf("Kinondoni", "Ilala", "Temeke", "Ubungo", "Kigamboni"),
        "Arusha" to listOf("Arusha Mjini", "Arusha Vijijini", "Meru", "Karatu", "Monduli", "Longido", "Ngorongoro"),
        "Dodoma" to listOf("Dodoma Mjini", "Bahi", "Chamwino", "Chemba", "Kondoa", "Kongwa", "Mpwapwa"),
        "Mwanza" to listOf("Nyamagana", "Ilemela", "Magu", "Sengerema", "Ukerewe", "Misungwi", "Kwimba", "Buchosa"),
        "Mbeya" to listOf("Mbeya Mjini", "Mbeya Vijijini", "Chunya", "Kyela", "Mbarali", "Rungwe", "Busokelo"),
        "Morogoro" to listOf("Morogoro Mjini", "Morogoro Vijijini", "Kilombero", "Kilosa", "Malinyi", "Mvomero", "Ulanga", "Gairo"),
        "Kilimanjaro" to listOf("Moshi Mjini", "Moshi Vijijini", "Hai", "Rombo", "Same", "Mwanga", "Siha"),
        "Tanga" to listOf("Tanga Mjini", "Handeni", "Kilindi", "Korogwe", "Lushoto", "Mkinga", "Muheza", "Pangani"),
        "Pwani" to listOf("Kibaha", "Bagamoyo", "Kisarawe", "Mafia", "Mkuranga", "Rufiji", "Kibiti"),
        "Zanzibar Mjini Magharibi" to listOf("Mjini", "Magharibi A", "Magharibi B"),
        "Zanzibar Kaskazini" to listOf("Kaskazini A", "Kaskazini B"),
        "Zanzibar Kusini" to listOf("Kati", "Kusini"),
        "Iringa" to listOf("Iringa Mjini", "Iringa Vijijini", "Kilolo", "Mufindi"),
        "Kagera" to listOf("Bukoba Mjini", "Bukoba Vijijini", "Biharamulo", "Karagwe", "Kyerwa", "Missenyi", "Muleba", "Ngara"),
        "Tabora" to listOf("Tabora Mjini", "Igunga", "Kaliua", "Nzega", "Sikonge", "Urambo", "Uyui"),
        "Kigoma" to listOf("Kigoma Ujiji", "Buhigwe", "Kakonko", "Kasulu", "Kibondo", "Uvinza"),
        "Shinyanga" to listOf("Shinyanga Mjini", "Kahama", "Kishapu", "Shinyanga Vijijini"),
        "Singida" to listOf("Singida Mjini", "Ikungi", "Iramba", "Manyoni", "Mkalama", "Itigi"),
        "Mara" to listOf("Musoma Mjini", "Bunda", "Butiama", "Rorya", "Serengeti", "Tarime"),
        "Ruvuma" to listOf("Songea Mjini", "Mbinga", "Namtumbo", "Nyasa", "Tunduru"),
        "Mtwara" to listOf("Mtwara Mjini", "Masasi", "Nanyumbu", "Newala", "Tandahimba"),
        "Lindi" to listOf("Lindi Mjini", "Kilwa", "Liwale", "Nachingwea", "Ruangwa"),
        "Manyara" to listOf("Babati Mjini", "Hanang", "Kiteto", "Mbulu", "Simanjiro"),
        "Geita" to listOf("Geita Mjini", "Bukombe", "Chato", "Mbogwe", "Nyang'hwale"),
        "Simiyu" to listOf("Bariadi", "Busega", "Itilima", "Maswa", "Meatu"),
        "Katavi" to listOf("Mpanda Mjini", "Mlele", "Tanganyika"),
        "Njombe" to listOf("Njombe Mjini", "Ludewa", "Makete", "Wanging'ombe"),
        "Rukwa" to listOf("Sumbawanga Mjini", "Kalambo", "Nkasi"),
        "Songwe" to listOf("Vwawa (Mbozi)", "Ileje", "Momba", "Songwe"),
        "Pemba Kaskazini" to listOf("Wete", "Micheweni"),
        "Pemba Kusini" to listOf("Chake Chake", "Mkoani")
    )

    val regions: List<String> = regionsWithDistricts.keys.toList()

    fun districtsFor(region: String): List<String> =
        regionsWithDistricts[region].orEmpty()

    /** Common Tanzanian ward (kata) suggestions for quick manual selection; users may also type any ward. */
    private val wardsByDistrict: Map<String, List<String>> = mapOf(
        "Kinondoni" to listOf("Msasani", "Mikocheni", "Kinondoni", "Mwananyamala", "Kijitonyama", "Makumbusho", "Kunduchi", "Mbezi Juu", "Kawe", "Hananasif", "Tandale", "Wazo"),
        "Ilala" to listOf("Upanga Mashariki", "Upanga Magharibi", "Kivukoni", "Kisutu", "Kariakoo", "Mchafukoge", "Ilala", "Buguruni", "Tabata", "Segerea", "Ukonga", "Kinyerezi"),
        "Temeke" to listOf("Kurasini", "Chang'ombe", "Temeke", "Keko", "Mbagala", "Mbagala Kuu", "Tandika", "Mtoni", "Yombo Vituka", "Azimio"),
        "Ubungo" to listOf("Sinza", "Ubungo", "Manzese", "Mabibo", "Kimara", "Mbezi", "Mbezi Louis", "Goba", "Saranga", "Makuburi", "Makurumla"),
        "Kigamboni" to listOf("Kigamboni", "Tungi", "Vijibweni", "Mjimwema", "Somangila", "Kibada", "Kimbiji", "Kisarawe II"),
        "Arusha Mjini" to listOf("Sekei", "Kati", "Kaloleni", "Ngarenaro", "Levolosi", "Themi", "Unga Limited", "Sombetini", "Sakina", "Njiro", "Moshono", "Olasiti"),
        "Dodoma Mjini" to listOf("Kikuyu Kaskazini", "Kikuyu Kusini", "Nzuguni", "Ipagala", "Kilimani", "Uhuru", "Majengo", "Viwandani", "Kizota", "Iyumbu", "Makole", "Miyuji"),
        "Nyamagana" to listOf("Nyegezi", "Mabatini", "Mbugani", "Mirongo", "Pamba", "Isamilo", "Igoma", "Mahina", "Mkuyuni", "Butimba", "Buhongwa"),
        "Ilemela" to listOf("Kirumba", "Kitangiri", "Pasiansi", "Nyakato", "Buswelu", "Mecco", "Kiseke", "Ilemela", "Kawekamo", "Bugogwa"),
        "Mbeya Mjini" to listOf("Forest", "Iwambi", "Mwakibete", "Uyole", "Iyela", "Maendeleo", "Majengo", "Nzovwe", "Sinde", "Isyesye"),
        "Morogoro Mjini" to listOf("Kihonda", "Mji Mkuu", "Mji Mpya", "Mazimbu", "Kichangani", "Kingolwira", "Bigwa", "Msamvu", "Mwembesongo"),
        "Moshi Mjini" to listOf("Kiboriloni", "Soweto", "Shanty Town", "Majengo", "Kilimanjaro", "Rau", "Miembeni", "Kiusa", "Pasua", "Longuo B"),
        "Tanga Mjini" to listOf("Chumbageni", "Mabawa", "Ngamiani Kati", "Nguvumali", "Raskazone", "Central", "Usagara", "Makorora"),
        "Bagamoyo" to listOf("Dunda", "Magomeni", "Nianjema", "Kerege", "Mapinga", "Kiromo", "Zinga"),
        "Kibaha" to listOf("Maili Moja", "Tumbi", "Picha ya Ndege", "Pangani", "Kongowe", "Misugusugu"),
        "Mjini" to listOf("Shangani", "Mkunazini", "Malindi", "Kikwajuni", "Mlandege", "Kwahani", "Rahaleo")
    )

    fun wardsFor(region: String, district: String): List<String> =
        wardsByDistrict[district.trim()].orEmpty()

    const val ADMIN_EMAIL = "shamteally03@gmail.com"
}

fun formatTsh(amount: Long): String {
    val nf = NumberFormat.getNumberInstance(Locale.US)
    return "TSh ${nf.format(amount)}"
}

fun formatDate(timestamp: Timestamp?): String {
    val date = (timestamp ?: return "Sasa hivi").toDate()
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
}

fun formatDateTime(timestamp: Timestamp?): String {
    val date = (timestamp ?: return "Sasa hivi").toDate()
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(date)
}

fun openPhoneDialer(context: Context, phone: String) {
    val clean = phone.trim()
    if (clean.isEmpty()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
    }
}

fun openWhatsApp(context: Context, phone: String, message: String) {
    val digits = phone.filter { it.isDigit() }
    val normalized = when {
        digits.startsWith("0") && digits.length >= 10 -> "255" + digits.drop(1)
        digits.startsWith("255") -> digits
        else -> digits
    }
    if (normalized.isEmpty()) return
    val uri = Uri.parse("https://wa.me/$normalized?text=${Uri.encode(message)}")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}

fun shareProperty(context: Context, property: Property) {
    val text = buildString {
        appendLine(property.title)
        appendLine("${formatTsh(property.priceTsh)}${if (property.listingTypeEnum == ListingType.RENT) "/mwezi" else ""}")
        appendLine("Eneo: ${property.displayLocationShort.ifBlank { listOf(property.specificLocation, property.district, property.region).filter { it.isNotBlank() }.joinToString(", ") }}")
        appendLine("Maelezo: ${property.description.take(180)}")
        appendLine("Imetolewa kupitia PataMakazi Tanzania")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, property.title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Shiriki Tangazo"))
    }
}

private val paymentRefRandom = java.security.SecureRandom()

fun generatePaymentReference(nowMillis: Long = System.currentTimeMillis()): String {
    val dateTag = SimpleDateFormat("yyMMdd", Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("Africa/Dar_es_Salaam")
    }.format(java.util.Date(nowMillis))
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val suffix = buildString(6) {
        repeat(6) {
            append(chars[paymentRefRandom.nextInt(chars.length)])
        }
    }
    return "PM-$dateTag-$suffix"
}

package com.example.localization

import androidx.compose.runtime.compositionLocalOf

enum class AppLanguage { SW, EN }

val LocalAppLanguage = compositionLocalOf { AppLanguage.SW }

fun tr(sw: String, en: String, lang: AppLanguage): String =
    if (lang == AppLanguage.SW) sw else en

object AppCopy {
    fun navHome(l: AppLanguage) = tr("Nyumbani", "Home", l)
    fun navSearch(l: AppLanguage) = tr("Tafuta", "Search", l)
    fun navAdd(l: AppLanguage) = tr("Weka", "Post", l)
    fun navAddFull(l: AppLanguage) = tr("Weka Tangazo", "Post Listing", l)
    fun navSaved(l: AppLanguage) = tr("Vipendwa", "Saved", l)
    fun navAccount(l: AppLanguage) = tr("Akaunti", "Account", l)

    fun appTagline(l: AppLanguage) = tr(
        "Pata nyumba, vyumba, ofisi na viwanja Tanzania nzima.",
        "Find homes, rooms, offices and land across Tanzania.",
        l
    )
    fun signInWithGoogle(l: AppLanguage) = tr("Ingia kwa Google", "Sign in with Google", l)
    fun featuredTitle(l: AppLanguage) = tr("Matangazo Maalum", "Featured Properties", l)
    fun recentTitle(l: AppLanguage) = tr("Zilizoongezwa Hivi Karibuni", "Recently Added", l)
    fun recommendedTitle(l: AppLanguage) = tr("Mapendekezo Kwako", "Recommended for You", l)
    fun allCategories(l: AppLanguage) = tr("Zote", "All", l)
    fun perMonth(l: AppLanguage) = tr("/mwezi", "/month", l)
    fun forRent(l: AppLanguage) = tr("Kukodisha", "For Rent", l)
    fun forSale(l: AppLanguage) = tr("Kuuza", "For Sale", l)
    fun searchPlaceholder(l: AppLanguage) = tr(
        "Tafuta mkoa, wilaya, kata au mtaa...",
        "Search region, district, ward or street...",
        l
    )
    fun filters(l: AppLanguage) = tr("Chuja", "Filters", l)
    fun bedrooms(l: AppLanguage) = tr("Vyumba", "Bedrooms", l)
    fun bathrooms(l: AppLanguage) = tr("Mabafu", "Bathrooms", l)
    fun region(l: AppLanguage) = tr("Mkoa", "Region", l)
    fun district(l: AppLanguage) = tr("Wilaya", "District", l)
    fun ward(l: AppLanguage) = tr("Kata", "Ward", l)
    fun streetOrNeighborhood(l: AppLanguage) = tr("Mtaa au Kitongoji", "Street or Neighborhood", l)
    fun areas(l: AppLanguage) = tr("Maeneo", "Areas", l)
    fun callOwner(l: AppLanguage) = tr("Piga Simu", "Call", l)
    fun whatsapp(l: AppLanguage) = tr("WhatsApp", "WhatsApp", l)
    fun requestViewing(l: AppLanguage) = tr("Omba Kuona Nyumba", "Request Viewing", l)
    fun share(l: AppLanguage) = tr("Shiriki", "Share", l)
    fun save(l: AppLanguage) = tr("Hifadhi", "Save", l)
    fun saved(l: AppLanguage) = tr("Imehifadhiwa", "Saved", l)
    fun myDashboard(l: AppLanguage) = tr("Dashibodi Yangu", "My Dashboard", l)
    fun paymentsTitle(l: AppLanguage) = tr("Malipo na Historia", "Payments & History", l)
    fun notificationsTitle(l: AppLanguage) = tr("Arifa", "Notifications", l)
    fun messagesTitle(l: AppLanguage) = tr("Ujumbe", "Messages", l)
    fun sendMessage(l: AppLanguage) = tr("Tuma Ujumbe", "Send Message", l)
    fun adminDashboard(l: AppLanguage) = tr("Dashibodi ya Msimamizi", "Admin Dashboard", l)
    fun signOut(l: AppLanguage) = tr("Toka Akaunti", "Sign Out", l)
    fun securityPinNotice(l: AppLanguage) = tr(
        "Usalama: PataMakazi haiombi PIN ya mtandao wa simu wala namba ya siri (OTP) kamwe. Malipo yote yanathibitishwa kwa mikono na msimamizi.",
        "Security: PataMakazi never asks for your mobile money PIN or OTP code. All payments are verified manually by an administrator.",
        l
    )
}

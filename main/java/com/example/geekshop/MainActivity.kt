package com.example.geekshop

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.util.Log
import android.util.LruCache
import android.util.Patterns
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SwitchCompat
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.edit
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

// ===================== CONSTANTS =====================

private const val LOG_TAG = "GeekShop"
private const val MAIN_CONTAINER_ID = 100001
private const val DETAIL_CONTAINER_ID = 100002
private const val DETAIL_HOST_ID = 100003
private const val DETAIL_TAG = "detail"
private const val KEY_TAB = "tab"
private const val KEY_QUERY = "query"
private const val KEY_FAV_ONLY = "favOnly"
private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
private val PARENT = ConstraintLayout.LayoutParams.PARENT_ID

// ===================== LANGUAGES (Kazakh, Russian, English) =====================

// Language is chosen automatically from the phone (kk / ru / en, otherwise English),
// and the user can change it on the About screen. The choice is saved in SharedPreferences.
object Lang {
    private const val PREFS = "geekshop_prefs"
    private const val KEY_LANG = "language"

    // "kk", "ru" or "en"
    var code: String = "en"
        private set

    fun init(ctx: Context) {
        val saved = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, null)
        code = saved ?: when (Locale.getDefault().language) {
            "kk" -> "kk"
            "ru" -> "ru"
            else -> "en"
        }
    }

    fun set(ctx: Context, newCode: String) {
        code = newCode
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_LANG, newCode) }
    }

    // Returns the text for the current language. Arguments fill %s / %d placeholders.
    fun t(key: String, vararg args: Any): String {
        val row = STRINGS[key] ?: return key
        val text = when (code) {
            "kk" -> row[0]
            "ru" -> row[1]
            else -> row[2]
        }
        return if (args.isEmpty()) text else String.format(text, *args)
    }

    // Every user-visible text: [Kazakh, Russian, English]
    private val STRINGS: Map<String, Array<String>> = mapOf(
        // tabs
        "tab_catalog" to arrayOf("Каталог", "Каталог", "Catalog"),
        "tab_cart" to arrayOf("Себет", "Корзина", "Cart"),
        "tab_orders" to arrayOf("Тапсырыстар", "Заказы", "Orders"),
        "tab_about" to arrayOf("Ақпарат", "О нас", "About"),
        // common
        "save" to arrayOf("Сақтау", "Сохранить", "Save"),
        "cancel" to arrayOf("Болдырмау", "Отмена", "Cancel"),
        "close" to arrayOf("Жабу", "Закрыть", "Close"),
        "no_app" to arrayOf("Бұл әрекетке қолданба табылмады", "Нет приложения для этого действия", "No app found for this action"),
        // main / detail screens
        "select_product" to arrayOf("Тауарды таңдаңыз", "Выберите товар", "Select a product"),
        "product_not_found" to arrayOf("Тауар табылмады", "Товар не найден", "Product not found"),
        "product_title" to arrayOf("Тауар", "Товар", "Product"),
        // catalog
        "search_hint" to arrayOf("🔍 Іздеу", "🔍 Поиск", "🔍 Search"),
        "fav_showing" to arrayOf("♥ Таңдаулылар көрсетілуде (барлығын көру үшін басыңыз)", "♥ Показаны избранные (нажмите, чтобы показать все)", "♥ Showing favorites (tap to show all)"),
        "fav_show" to arrayOf("♡ Таңдаулыларды көрсету (%d)", "♡ Показать избранное (%d)", "♡ Show favorites (%d)"),
        "no_products" to arrayOf("Тауар табылмады", "Товары не найдены", "No products found"),
        "no_favorites" to arrayOf("Таңдаулылар әлі жоқ. Тауарға ♡ басыңыз.", "Избранного пока нет. Нажмите ♡ у товара.", "No favorites yet. Tap ♡ on a product to add it."),
        "menu_edit" to arrayOf("✏️ Өңдеу", "✏️ Редактировать", "✏️ Edit"),
        "menu_delete" to arrayOf("🗑 Жою", "🗑 Удалить", "🗑 Delete"),
        // product form
        "form_new" to arrayOf("Жаңа тауар", "Новый товар", "New product"),
        "form_edit" to arrayOf("Тауарды өңдеу", "Редактирование товара", "Edit product"),
        "f_name" to arrayOf("Атауы *", "Название *", "Name *"),
        "f_emoji" to arrayOf("Эмодзи (мысалы 🦸)", "Эмодзи (например 🦸)", "Emoji (e.g. 🦸)"),
        "f_category" to arrayOf("Санаты (мысалы Аниме)", "Категория (например Аниме)", "Category (e.g. Anime)"),
        "f_price" to arrayOf("Бағасы, ₸ *", "Цена, ₸ *", "Price, ₸ *"),
        "f_description" to arrayOf("Сипаттама", "Описание", "Description"),
        "f_photo" to arrayOf("Сурет сілтемесі", "Ссылка на фото", "Photo URL"),
        "f_phone" to arrayOf("Сатушының телефоны", "Телефон продавца", "Seller phone"),
        "f_email" to arrayOf("Электрондық пошта", "Эл. почта", "Email"),
        "f_address" to arrayOf("Мекенжай (картаға)", "Адрес (для карты)", "Address (for map)"),
        "err_name" to arrayOf("Атауын жазыңыз", "Введите название", "Enter a name"),
        "err_price" to arrayOf("Дұрыс баға жазыңыз", "Введите корректную цену", "Enter a valid price"),
        "err_email" to arrayOf("Пошта дұрыс емес", "Неверная почта", "Invalid email"),
        "cat_other" to arrayOf("Басқа", "Другое", "Other"),
        // cart
        "cart_empty" to arrayOf("Себет бос 🛒", "Корзина пуста 🛒", "Your cart is empty 🛒"),
        "items_total" to arrayOf("Тауарлар: %d ₸", "Товары: %d ₸", "Items: %d ₸"),
        "pickup" to arrayOf("🏪 Өзі алу", "🏪 Самовывоз", "🏪 Pickup"),
        "delivery" to arrayOf("🚚 Жеткізу", "🚚 Доставка", "🚚 Delivery"),
        "street_hint" to arrayOf("Көше, үй, пәтер", "Улица, дом, квартира", "Street, house, flat"),
        "choose_district" to arrayOf("Ауданды таңдаңыз", "Выберите район", "Choose district"),
        "address_label" to arrayOf("Мекенжай", "Адрес", "Address"),
        "district_label" to arrayOf("Аудан", "Район", "District"),
        "how_get" to arrayOf("Тапсырысты қалай аласыз", "Как получить заказ", "How to get the order"),
        "payment_label" to arrayOf("Төлем", "Оплата", "Payment"),
        "pay_now" to arrayOf("💳 Қазір төлеу (демо)", "💳 Оплатить сейчас (демо)", "💳 Pay now (demo)"),
        "pay_pickup" to arrayOf("💵 Алған кезде", "💵 При получении", "💵 At pickup"),
        "pay_delivery" to arrayOf("💵 Жеткізгенде", "💵 При доставке", "💵 On delivery"),
        "place_order" to arrayOf("✅ Тапсырыс беру", "✅ Оформить заказ", "✅ Place order"),
        "demo_note" to arrayOf(
            "Демо: нақты ақша алынбайды. Нақты нұсқада төлем қызметі қосылады.",
            "Демо: реальные деньги не списываются. В реальной версии подключается платёжный сервис.",
            "Demo: no real money is charged. The payment service is connected in the real version."
        ),
        "choose_district_hint" to arrayOf("Құны мен уақытын көру үшін ауданды таңдаңыз.", "Выберите район, чтобы увидеть стоимость и время.", "Choose a district to see the fee and time."),
        "delivery_info" to arrayOf("Шамамен %s км, жеткізу уақыты шамамен %d мин", "Примерно %s км, время доставки около %d мин", "About %s km away, delivery time about %d min"),
        "delivery_fee" to arrayOf("Жеткізу құны: %d ₸", "Стоимость доставки: %d ₸", "Delivery fee: %d ₸"),
        "total_pay" to arrayOf("Төлейтін сома: %d ₸", "Итого к оплате: %d ₸", "Total to pay: %d ₸"),
        "enter_address" to arrayOf("Мекенжайды жазыңыз", "Введите адрес", "Enter the address"),
        "order_placed" to arrayOf("Тапсырыс қабылданды!", "Заказ оформлен!", "Order placed!"),
        "added_to_cart" to arrayOf("Себетке қосылды", "Добавлено в корзину", "Added to cart"),
        // orders
        "no_orders" to arrayOf("Тапсырыстар әлі жоқ. Себетке тауар салып, тапсырыс беріңіз.", "Заказов пока нет. Добавьте товары в корзину и оформите заказ.", "No orders yet. Add products to the cart and place an order."),
        "order_number" to arrayOf("Тапсырыс №%d", "Заказ №%d", "Order #%d"),
        "order_total" to arrayOf("Жиыны: %d ₸", "Итого: %d ₸", "Total: %d ₸"),
        "order_delivery" to arrayOf("%s km, шамамен %d мин, жеткізу %d ₸", "%s km, около %d мин, доставка %d ₸", "%s km, about %d min, fee %d ₸"),
        "order_pickup_addr" to arrayOf("🏪 Өзі алу: %s", "🏪 Самовывоз: %s", "🏪 Pickup: %s"),
        "paid_demo" to arrayOf("✅ Төленді (демо, нақты төлем жоқ)", "✅ Оплачено (демо, без реального списания)", "✅ Paid (demo, no real charge)"),
        "show_qr" to arrayOf("📱 QR-кодты көрсету", "📱 Показать QR-код", "📱 Show order QR code"),
        "order_code_title" to arrayOf("Тапсырыс коды", "Код заказа", "Order code"),
        "qr_courier" to arrayOf("Бұл кодты курьерге көрсетіңіз.", "Покажите этот код курьеру.", "Show this code to the courier."),
        "qr_seller" to arrayOf("Бұл кодты сатушыға көрсетіңіз.", "Покажите этот код продавцу.", "Show this code to the seller."),
        // about
        "about_text" to arrayOf(
            "Pop-culture сүйетіндерге арналған дүкен: манга, комикс, аниме, фильм, видеоойын және кітап.",
            "Магазин для фанатов pop-culture: манга, комиксы, аниме, фильмы, видеоигры и книги.",
            "A shop for pop-culture fans: manga, comics, anime, movies, video games and books."
        ),
        "dark_mode" to arrayOf("🌙 Қараңғы режим", "🌙 Тёмная тема", "🌙 Dark mode"),
        "language" to arrayOf("🌐 Тіл", "🌐 Язык", "🌐 Language"),
        "contact" to arrayOf("Байланыс", "Контакты", "Contact"),
        "hide_contacts" to arrayOf("🙈 Контактілерді жасыру", "🙈 Скрыть контакты", "🙈 Hide contacts"),
        "show_contacts" to arrayOf("📇 Контактілерді көрсету", "📇 Показать контакты", "📇 Show contacts"),
        "call_shop" to arrayOf("📞 Дүкенге қоңырау", "📞 Позвонить в магазин", "📞 Call the shop"),
        "write_us" to arrayOf("✉️ Бізге жазу", "✉️ Написать нам", "✉️ Write to us"),
        "show_map" to arrayOf("📍 Картада көрсету", "📍 Показать на карте", "📍 Show on map"),
        // product detail
        "phone_label" to arrayOf("Телефон", "Телефон", "Phone"),
        "email_label" to arrayOf("Пошта", "Почта", "Email"),
        "address_info" to arrayOf("Мекенжай", "Адрес", "Address"),
        "description" to arrayOf("Сипаттама", "Описание", "Description"),
        "contact_section" to arrayOf("Байланыс", "Контакты", "Contact"),
        "in_cart" to arrayOf("Себетте: %d", "В корзине: %d", "In cart: %d"),
        "in_favorites" to arrayOf("♥ Таңдаулыларда", "♥ В избранном", "♥ In favorites"),
        "add_favorites" to arrayOf("♡ Таңдаулыларға қосу", "♡ В избранное", "♡ Add to favorites"),
        "add_to_cart" to arrayOf("🛒 Себетке қосу", "🛒 В корзину", "🛒 Add to cart"),
        "call_seller" to arrayOf("📞 Сатушыға қоңырау", "📞 Позвонить продавцу", "📞 Call seller"),
        "send_email" to arrayOf("✉️ Хат жіберу", "✉️ Написать письмо", "✉️ Send email"),
        "email_subject" to arrayOf("Сұрақ: %s", "Вопрос: %s", "Question about: %s"),
        "search_web" to arrayOf("🌐 Интернеттен іздеу", "🌐 Искать в интернете", "🌐 Search on web"),
        "share" to arrayOf("🔗 Бөлісу", "🔗 Поделиться", "🔗 Share"),
        "share_title" to arrayOf("Бөлісу", "Поделиться", "Share")
    )
}

// Shortcut for Lang.t
fun tr(key: String, vararg args: Any): String = Lang.t(key, *args)

// ===================== SETTINGS (dark mode, saved to the phone) =====================

object AppSettings {
    private const val PREFS = "geekshop_prefs"
    private const val KEY_MODE = "night_mode"

    // Called before each activity is created, so the chosen theme is always used
    fun apply(ctx: Context) {
        val mode = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun setDark(ctx: Context, dark: Boolean) {
        val mode = if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(KEY_MODE, mode) }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun isDark(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
}

// ===================== MODEL / DATA =====================

data class Product(
    val id: Long = 0,
    val name: String,
    val category: String,
    val price: Int,
    val description: String,
    val emoji: String,
    val phone: String,
    val email: String,
    val address: String,
    val imageUrl: String
)

object Shop {
    const val PHONE = "+77004794080"
    const val EMAIL = "info@geekshop.kz"
    const val ADDRESS = "Almaty, Zhibek Zholy Avenue 110, floor 1"
}

// Cart uses HashMap (product id -> quantity) and HashSet (favorite ids)
object Cart {
    val quantities = HashMap<Long, Int>()
    val favorites = HashSet<Long>()

    fun add(id: Long) { quantities[id] = (quantities[id] ?: 0) + 1 }
    fun remove(id: Long) { quantities.remove(id) }
    fun total(products: List<Product>): Int = products.sumOf { (quantities[it.id] ?: 0) * it.price }
}

// DEMO delivery: distances are approximate straight-line values from the shop to each district.
// The real version calculates the distance from the typed address with a map API.
object Delivery {
    const val BASE_FEE = 500
    const val PER_KM = 150
    const val PREP_MINUTES = 15
    const val SPEED_KMH = 25.0

    val districts = linkedMapOf(
        "Almaly" to 1.5,
        "Turksib" to 6.0,
        "Bostandyk" to 5.0,
        "Auezov" to 7.0,
        "Medeu" to 12.0,
        "Alatau" to 20.0
    )

    fun fee(km: Double): Int = BASE_FEE + (km * PER_KM).roundToInt()
    fun minutes(km: Double): Int = PREP_MINUTES + (km / SPEED_KMH * 60).roundToInt()
}

data class OrderLine(val name: String, val qty: Int, val price: Int)

data class Order(
    val id: Int,
    val lines: List<OrderLine>,
    val itemsTotal: Int,
    val delivery: Boolean,
    val address: String,
    val district: String,
    val distanceKm: Double,
    val deliveryFee: Int,
    val etaMinutes: Int,
    val payNow: Boolean
) {
    val total: Int get() = itemsTotal + deliveryFee
}

// Orders are kept in memory for the demo
object Orders {
    val list = ArrayList<Order>()
    private var nextId = 1

    fun create(lines: List<OrderLine>, delivery: Boolean, address: String, district: String, payNow: Boolean): Order {
        val km = Delivery.districts[district] ?: 0.0
        val order = Order(
            id = nextId++,
            lines = lines,
            itemsTotal = lines.sumOf { it.price * it.qty },
            delivery = delivery,
            address = address,
            district = district,
            distanceKm = if (delivery) km else 0.0,
            deliveryFee = if (delivery) Delivery.fee(km) else 0,
            etaMinutes = if (delivery) Delivery.minutes(km) else 0,
            payNow = payNow
        )
        list.add(0, order)
        return order
    }
}

// Seed products with shared shop contact info. Photos come from loremflickr (keyword photos).
private fun item(
    name: String, category: String, price: Int, emoji: String,
    description: String, keywords: String
) = Product(
    name = name, category = category, price = price, description = description, emoji = emoji,
    phone = Shop.PHONE, email = Shop.EMAIL, address = Shop.ADDRESS,
    imageUrl = "https://loremflickr.com/800/600/$keywords"
)

val SEED = listOf(
    item("Attack on Titan, Vol. 1", "Manga", 2800, "📚",
        "Dark fantasy manga about humanity fighting giant Titans behind massive walls. Paperback, first volume of the series.",
        "manga,titan"),
    item("Naruto, Vol. 1", "Manga", 2500, "🍥",
        "The first volume of the ninja adventure of Naruto Uzumaki. Paperback, Japanese reading direction.",
        "manga,naruto"),
    item("JoJo's Bizarre Adventure Figure", "Figure", 16000, "🗿",
        "Hand-painted collectible figure, 20 cm, with a detailed stand.",
        "figure,anime"),
    item("Batman: The Dark Knight Returns", "Comics", 4500, "🦇",
        "Classic graphic novel by Frank Miller. Hardcover edition for collectors.",
        "comics,batman"),
    item("Spider-Man: Into the Spider-Verse", "Movie", 3500, "🕷",
        "Animated superhero film on DVD. Special edition with bonus features.",
        "dvd,spiderman"),
    item("Your Name. Poster A2", "Anime", 1500, "🎌",
        "High-quality A2 poster from the anime film Your Name. Printed on thick paper.",
        "anime,poster"),
    item("The Witcher 3: Wild Hunt", "Video Game", 9500, "🎮",
        "Open-world action RPG. Digital and physical edition for PC and consoles.",
        "videogame,witcher"),
    item("Dune by Frank Herbert", "Book", 4200, "📖",
        "Science fiction classic about the desert planet Arrakis. New paperback edition.",
        "book,scifi"),
    item("Pikachu Plush, 25 cm", "Merch", 6000, "⚡",
        "Soft official-style Pikachu plush toy, 25 cm, safe for children.",
        "plush,pikachu")
)

// SQLite database: create, read, update, delete (CRUD)
class ProductDb(context: Context) : SQLiteOpenHelper(context, "geekshop.db", null, 4) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE products (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, category TEXT, " +
                    "price INTEGER, description TEXT, emoji TEXT, phone TEXT, email TEXT, address TEXT, image_url TEXT)"
        )
        SEED.forEach { db.insert("products", null, it.toValues()) }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS products")
        onCreate(db)
    }

    fun getAll(): ArrayList<Product> {
        val list = ArrayList<Product>()
        readableDatabase.query("products", null, null, null, null, null, "name").use { c ->
            while (c.moveToNext()) {
                list.add(
                    Product(
                        id = c.getLong(0), name = c.getString(1), category = c.getString(2),
                        price = c.getInt(3), description = c.getString(4), emoji = c.getString(5),
                        phone = c.getString(6), email = c.getString(7), address = c.getString(8),
                        imageUrl = c.getString(9) ?: ""
                    )
                )
            }
        }
        return list
    }

    fun save(p: Product) {
        if (p.id == 0L) writableDatabase.insert("products", null, p.toValues())
        else writableDatabase.update("products", p.toValues(), "id = ?", arrayOf(p.id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("products", "id = ?", arrayOf(id.toString()))
    }

    private fun Product.toValues() = ContentValues().apply {
        put("name", name); put("category", category); put("price", price); put("description", description)
        put("emoji", emoji); put("phone", phone); put("email", email); put("address", address)
        put("image_url", imageUrl)
    }
}

// Shared repository: all screens read products through here
object Repo {
    private var db: ProductDb? = null
    val products = ArrayList<Product>()

    fun init(ctx: Context) {
        if (db == null) {
            db = ProductDb(ctx.applicationContext)
            reload()
        }
    }

    private fun database(): ProductDb = db ?: throw IllegalStateException("Repo is not initialised")

    fun reload() {
        products.clear()
        products.addAll(database().getAll())
    }

    fun find(id: Long): Product? = products.firstOrNull { it.id == id }

    fun save(p: Product) {
        database().save(p)
        reload()
    }

    fun delete(id: Long) {
        database().delete(id)
        Cart.remove(id)
        Cart.favorites.remove(id)
        reload()
    }
}

// ===================== IMAGE LOADING (background thread + memory cache) =====================

object Images {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val pool = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())

    fun load(url: String, view: ImageView) {
        view.tag = url
        view.setImageDrawable(null)
        if (url.isBlank()) return
        val cached = cache.get(url)
        if (cached != null) {
            view.setImageBitmap(cached)
            return
        }
        pool.execute {
            val bitmap = try {
                download(url)
            } catch (e: Exception) {
                Log.w(LOG_TAG, "Image failed to load: $url", e)
                null
            }
            if (bitmap != null) {
                cache.put(url, bitmap)
                main.post { if (view.tag == url) view.setImageBitmap(bitmap) }
            }
        }
    }

    private fun download(url: String): Bitmap? {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.instanceFollowRedirects = true
        try {
            return conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } finally {
            conn.disconnect()
        }
    }
}

// ===================== HELPERS =====================

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

// Reads a theme colour (works with light and dark themes)
fun Context.attrColor(attr: Int, fallback: Int): Int {
    val ta = obtainStyledAttributes(intArrayOf(attr))
    val color = ta.getColorStateList(0)?.defaultColor ?: fallback
    ta.recycle()
    return color
}

fun Context.textPrimary(): Int = attrColor(android.R.attr.textColorPrimary, Color.BLACK)
fun Context.textSecondary(): Int = attrColor(android.R.attr.textColorSecondary, Color.GRAY)
fun Context.accentColor(): Int = attrColor(com.google.android.material.R.attr.colorPrimary, Color.rgb(94, 92, 230))

// TextView factory
fun Context.tv(text: String = "", size: Float = 16f, bold: Boolean = false, color: Int? = null): TextView {
    val textColor = color ?: textPrimary()
    return TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(textColor)
        if (bold) setTypeface(null, Typeface.BOLD)
    }
}

// Material button factory
fun Context.btn(label: String, outlined: Boolean = false, onClick: () -> Unit): MaterialButton {
    val style = if (outlined) com.google.android.material.R.attr.materialButtonOutlinedStyle
    else com.google.android.material.R.attr.materialButtonStyle
    return MaterialButton(this, null, style).apply {
        text = label
        setOnClickListener { onClick() }
    }
}

fun Context.column(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

// LinearLayout params with optional top margin and weight
fun Context.lp(w: Int = MATCH, h: Int = WRAP, top: Int = 0, weight: Float = 0f): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(w, h, weight).apply { topMargin = dp(top) }

// Starts an intent safely. Shows a message instead of crashing if no app can handle it.
fun safeStart(ctx: Context, i: Intent) {
    try {
        ctx.startActivity(i)
    } catch (e: ActivityNotFoundException) {
        Log.e(LOG_TAG, "No app found for this action", e)
        Toast.makeText(ctx, tr("no_app"), Toast.LENGTH_SHORT).show()
    }
}

// QR code bitmap for the order code
fun makeQr(text: String, size: Int): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    for (x in 0 until size) {
        for (y in 0 until size) {
            bitmap.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
        }
    }
    return bitmap
}

// Add / edit product dialog with validation
fun showProductForm(ctx: Context, existing: Product?, onSave: (Product) -> Unit) {
    val column = ctx.column().apply { setPadding(ctx.dp(20), ctx.dp(8), ctx.dp(20), 0) }

    fun field(hintText: String, value: String, type: Int = InputType.TYPE_CLASS_TEXT): EditText {
        val edit = EditText(ctx)
        edit.hint = hintText
        edit.setText(value)
        edit.inputType = type
        column.addView(edit, ctx.lp(top = 4))
        return edit
    }

    val name = field(tr("f_name"), existing?.name.orEmpty())
    val emoji = field(tr("f_emoji"), existing?.emoji.orEmpty())
    val category = field(tr("f_category"), existing?.category.orEmpty())
    val price = field(tr("f_price"), existing?.price?.toString().orEmpty(), InputType.TYPE_CLASS_NUMBER)
    val description = field(tr("f_description"), existing?.description.orEmpty())
    val photo = field(tr("f_photo"), existing?.imageUrl.orEmpty(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
    val phone = field(tr("f_phone"), existing?.phone ?: Shop.PHONE, InputType.TYPE_CLASS_PHONE)
    val email = field(tr("f_email"), existing?.email ?: Shop.EMAIL, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
    val address = field(tr("f_address"), existing?.address ?: Shop.ADDRESS)

    val scroll = ScrollView(ctx).apply { addView(column) }
    val dialog = AlertDialog.Builder(ctx)
        .setTitle(if (existing == null) tr("form_new") else tr("form_edit"))
        .setView(scroll)
        .setPositiveButton(tr("save"), null)
        .setNegativeButton(tr("cancel"), null)
        .create()

    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val n = name.text.toString().trim()
            val p = price.text.toString().toIntOrNull()
            val e = email.text.toString().trim()
            var ok = true
            if (n.isEmpty()) { name.error = tr("err_name"); ok = false }
            if (p == null || p <= 0) { price.error = tr("err_price"); ok = false }
            if (e.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
                email.error = tr("err_email"); ok = false
            }
            if (ok) {
                onSave(
                    Product(
                        id = existing?.id ?: 0L,
                        name = n,
                        category = category.text.toString().trim().ifEmpty { tr("cat_other") },
                        price = p ?: 0,
                        description = description.text.toString().trim(),
                        emoji = emoji.text.toString().trim().ifEmpty { "🎁" },
                        phone = phone.text.toString().trim(),
                        email = e,
                        address = address.text.toString().trim(),
                        imageUrl = photo.text.toString().trim()
                    )
                )
                dialog.dismiss()
            }
        }
    }
    dialog.show()
}

// ===================== TABS =====================

enum class Tab(val id: Int, private val titleKey: String, val icon: Int) {
    CATALOG(1, "tab_catalog", android.R.drawable.ic_menu_gallery),
    CART(2, "tab_cart", android.R.drawable.ic_menu_agenda),
    ORDERS(3, "tab_orders", android.R.drawable.ic_menu_today),
    ABOUT(4, "tab_about", android.R.drawable.ic_menu_info_details);

    // Tab name in the current language
    fun label(): String = tr(titleKey)
}

// ===================== MAIN ACTIVITY =====================

class MainActivity : AppCompatActivity() {
    private lateinit var toolbar: MaterialToolbar
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var detailHolder: FrameLayout
    private lateinit var detailPlaceholder: TextView
    private var currentTab = Tab.CATALOG
    private var syncingNav = false
    private var wide = false

    override fun onCreate(savedInstanceState: Bundle?) {
        AppSettings.apply(this)
        setTheme(com.google.android.material.R.style.Theme_MaterialComponents_DayNight_NoActionBar)
        super.onCreate(savedInstanceState)
        Log.d(LOG_TAG, "MainActivity onCreate")

        Lang.init(this)
        Repo.init(this)
        wide = resources.configuration.smallestScreenWidthDp >= 600
        currentTab = Tab.values().firstOrNull { it.id == savedInstanceState?.getInt(KEY_TAB) } ?: Tab.CATALOG

        setContentView(buildUi())

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handleBack()
        })
        supportFragmentManager.addOnBackStackChangedListener { updateDetailPlaceholder() }

        if (savedInstanceState == null) showTab(Tab.CATALOG) else syncNav()
        updateDetailPlaceholder()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, currentTab.id)
    }

    override fun onStart() { super.onStart(); Log.d(LOG_TAG, "MainActivity onStart") }
    override fun onResume() { super.onResume(); Log.d(LOG_TAG, "MainActivity onResume") }
    override fun onPause() { Log.d(LOG_TAG, "MainActivity onPause"); super.onPause() }
    override fun onStop() { Log.d(LOG_TAG, "MainActivity onStop"); super.onStop() }
    override fun onDestroy() { Log.d(LOG_TAG, "MainActivity onDestroy"); super.onDestroy() }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        Log.d(LOG_TAG, "MainActivity config changed: orientation=${newConfig.orientation}")
    }

    // Builds the whole screen in code: ConstraintLayout root, LinearLayout content, bottom navigation
    private fun buildUi(): View {
        toolbar = MaterialToolbar(this).apply {
            id = View.generateViewId()
            title = currentTab.label()
        }

        val mainHolder = FrameLayout(this).apply { id = MAIN_CONTAINER_ID }

        detailPlaceholder = tv(tr("select_product"), 16f, color = textSecondary()).apply { gravity = Gravity.CENTER }
        detailHolder = FrameLayout(this).apply {
            id = DETAIL_CONTAINER_ID
            addView(detailPlaceholder, FrameLayout.LayoutParams(MATCH, MATCH))
            visibility = if (wide) View.VISIBLE else View.GONE
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(mainHolder, LinearLayout.LayoutParams(0, MATCH, 1f))
            addView(detailHolder, LinearLayout.LayoutParams(0, MATCH, 1.5f))
        }

        bottomNav = BottomNavigationView(this).apply {
            id = View.generateViewId()
            Tab.values().forEach { tab -> menu.add(Menu.NONE, tab.id, tab.id, tab.label()).setIcon(tab.icon) }
            setOnItemSelectedListener { item ->
                if (!syncingNav) showTab(Tab.values().first { it.id == item.itemId })
                true
            }
        }

        return ConstraintLayout(this).apply {
            addView(toolbar, ConstraintLayout.LayoutParams(0, WRAP).apply {
                topToTop = PARENT
                startToStart = PARENT
                endToEnd = PARENT
            })
            addView(content, ConstraintLayout.LayoutParams(0, 0).apply {
                topToBottom = toolbar.id
                bottomToTop = bottomNav.id
                startToStart = PARENT
                endToEnd = PARENT
            })
            addView(bottomNav, ConstraintLayout.LayoutParams(0, WRAP).apply {
                bottomToBottom = PARENT
                startToStart = PARENT
                endToEnd = PARENT
            })
        }
    }

    // replace() switches the tab fragment
    fun showTab(tab: Tab) {
        if (tab == currentTab && supportFragmentManager.findFragmentByTag(tab.name) != null) return
        currentTab = tab
        val fragment: Fragment = when (tab) {
            Tab.CATALOG -> CatalogFragment()
            Tab.CART -> CartFragment()
            Tab.ORDERS -> OrdersFragment()
            Tab.ABOUT -> AboutFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(MAIN_CONTAINER_ID, fragment, tab.name)
            .commit()
        syncNav()
    }

    private fun syncNav() {
        toolbar.title = currentTab.label()
        if (bottomNav.selectedItemId != currentTab.id) {
            syncingNav = true
            bottomNav.selectedItemId = currentTab.id
            syncingNav = false
        }
    }

    // Tablet: product details appear on the right. Phone: a separate DetailActivity opens.
    fun openProduct(p: Product) {
        if (wide) {
            val tx = supportFragmentManager.beginTransaction()
            val fragment = ProductDetailFragment.newInstance(p.id)
            if (supportFragmentManager.findFragmentById(DETAIL_CONTAINER_ID) == null) {
                tx.add(DETAIL_CONTAINER_ID, fragment, DETAIL_TAG)
            } else {
                tx.replace(DETAIL_CONTAINER_ID, fragment, DETAIL_TAG)
            }
            tx.addToBackStack(DETAIL_TAG).commit()
        } else {
            safeStart(this, Intent(this, DetailActivity::class.java).putExtra(DetailActivity.EXTRA_ID, p.id))
        }
    }

    fun closeDetail() {
        supportFragmentManager.popBackStack(DETAIL_TAG, FragmentManager.POP_BACK_STACK_INCLUSIVE)
    }

    private fun updateDetailPlaceholder() {
        detailPlaceholder.visibility =
            if (supportFragmentManager.backStackEntryCount == 0) View.VISIBLE else View.GONE
    }

    private fun handleBack() {
        when {
            supportFragmentManager.backStackEntryCount > 0 -> supportFragmentManager.popBackStack()
            currentTab != Tab.CATALOG -> showTab(Tab.CATALOG)
            else -> finish()
        }
    }
}

// ===================== PRODUCT DETAIL ACTIVITY (explicit Intent, phones) =====================

class DetailActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_ID = "product_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppSettings.apply(this)
        setTheme(com.google.android.material.R.style.Theme_MaterialComponents_DayNight_NoActionBar)
        super.onCreate(savedInstanceState)
        Log.d(LOG_TAG, "DetailActivity onCreate")

        Lang.init(this)
        Repo.init(this)
        val productId = intent.getLongExtra(EXTRA_ID, 0L)
        val product = Repo.find(productId)

        val host = FrameLayout(this).apply { this.id = DETAIL_HOST_ID }
        val toolbar = MaterialToolbar(this).apply {
            title = product?.name ?: tr("product_title")
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setNavigationOnClickListener { finish() }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(toolbar, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(host, LinearLayout.LayoutParams(MATCH, 0, 1f))
        }
        setContentView(root)

        if (product == null) {
            host.addView(tv(tr("product_not_found"), 16f).apply { setPadding(dp(20), dp(20), dp(20), dp(20)) })
        } else if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .add(DETAIL_HOST_ID, ProductDetailFragment.newInstance(productId))
                .commit()
        }
    }

    override fun onStart() { super.onStart(); Log.d(LOG_TAG, "DetailActivity onStart") }
    override fun onResume() { super.onResume(); Log.d(LOG_TAG, "DetailActivity onResume") }
    override fun onPause() { Log.d(LOG_TAG, "DetailActivity onPause"); super.onPause() }
    override fun onStop() { Log.d(LOG_TAG, "DetailActivity onStop"); super.onStop() }
    override fun onDestroy() { Log.d(LOG_TAG, "DetailActivity onDestroy"); super.onDestroy() }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        Log.d(LOG_TAG, "DetailActivity config changed: orientation=${newConfig.orientation}")
    }
}

// ===================== CATALOG FRAGMENT (RecyclerView + search + favorites) =====================

class CatalogFragment : Fragment() {
    private var query = ""
    private var favoritesOnly = false
    private val shown = ArrayList<Product>()
    private lateinit var productAdapter: ProductAdapter
    private lateinit var favButton: MaterialButton
    private lateinit var emptyText: TextView

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        query = savedInstanceState?.getString(KEY_QUERY).orEmpty()
        favoritesOnly = savedInstanceState?.getBoolean(KEY_FAV_ONLY) ?: false

        productAdapter = ProductAdapter(
            shown,
            onClick = { p -> (activity as? MainActivity)?.openProduct(p) },
            onLong = { p -> showItemMenu(p) }
        )

        val search = EditText(ctx).apply {
            hint = tr("search_hint")
            setSingleLine(true)
            setText(query)
            doAfterTextChanged {
                query = it?.toString()?.trim().orEmpty()
                refresh()
            }
        }

        favButton = ctx.btn("", outlined = true) {
            favoritesOnly = !favoritesOnly
            refresh()
        }

        emptyText = ctx.tv(tr("no_products"), color = ctx.textSecondary()).apply {
            gravity = Gravity.CENTER
            setPadding(0, ctx.dp(24), 0, ctx.dp(24))
        }

        val list = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
            this.adapter = productAdapter
            clipToPadding = false
            setPadding(0, 0, 0, ctx.dp(80))
        }

        val column = ctx.column().apply {
            setPadding(ctx.dp(12), ctx.dp(12), ctx.dp(12), 0)
            addView(search, ctx.lp(h = WRAP))
            addView(favButton, ctx.lp(top = 8))
            addView(emptyText, ctx.lp())
            addView(list, ctx.lp(h = 0, top = 8, weight = 1f))
        }

        val fab = FloatingActionButton(ctx).apply {
            setImageResource(android.R.drawable.ic_input_add)
            setOnClickListener {
                showProductForm(ctx, null) { p ->
                    Repo.save(p)
                    refresh()
                }
            }
        }

        return FrameLayout(ctx).apply {
            addView(column, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(fab, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END).apply {
                setMargins(ctx.dp(16), ctx.dp(16), ctx.dp(16), ctx.dp(16))
            })
        }
    }

    override fun onResume() {
        super.onResume()
        Log.d(LOG_TAG, "CatalogFragment onResume")
        refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_QUERY, query)
        outState.putBoolean(KEY_FAV_ONLY, favoritesOnly)
    }

    private fun refresh() {
        if (!::productAdapter.isInitialized || !::favButton.isInitialized) return
        shown.clear()
        Repo.products.filterTo(shown) { p ->
            (query.isBlank() || p.name.contains(query, true) || p.category.contains(query, true)) &&
                    (!favoritesOnly || p.id in Cart.favorites)
        }
        productAdapter.notifyDataSetChanged()
        favButton.text = if (favoritesOnly) tr("fav_showing") else tr("fav_show", Cart.favorites.size)
        emptyText.text = if (favoritesOnly) tr("no_favorites") else tr("no_products")
        emptyText.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showItemMenu(p: Product) {
        val ctx = requireContext()
        AlertDialog.Builder(ctx)
            .setTitle(p.name)
            .setItems(arrayOf(tr("menu_edit"), tr("menu_delete"))) { _, which ->
                if (which == 0) {
                    showProductForm(ctx, p) { updated ->
                        Repo.save(updated)
                        refresh()
                    }
                } else {
                    Repo.delete(p.id)
                    (activity as? MainActivity)?.closeDetail()
                    refresh()
                }
            }
            .show()
    }
}

// RecyclerView adapter with ViewHolder and MaterialCardView items
class ProductAdapter(
    private val items: List<Product>,
    private val onClick: (Product) -> Unit,
    private val onLong: (Product) -> Unit
) : RecyclerView.Adapter<ProductAdapter.VH>() {

    class VH(
        val card: MaterialCardView,
        val emoji: TextView,
        val photo: ImageView,
        val name: TextView,
        val category: TextView,
        val price: TextView,
        val fav: TextView
    ) : RecyclerView.ViewHolder(card)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val emoji = ctx.tv("", 26f).apply { gravity = Gravity.CENTER }
        val photo = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val photoFrame = FrameLayout(ctx).apply {
            id = View.generateViewId()
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(60, 94, 92, 230))
            }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            addView(emoji, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(photo, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        val name = ctx.tv("", 17f, bold = true).apply {
            id = View.generateViewId()
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val category = ctx.tv("", 13f, color = ctx.textSecondary()).apply { id = View.generateViewId() }
        val price = ctx.tv("", 16f, bold = true, color = ctx.accentColor()).apply { id = View.generateViewId() }
        val fav = ctx.tv("♥", 22f, color = ctx.accentColor()).apply { id = View.generateViewId() }

        // ConstraintLayout arranges the photo, texts and heart inside each card
        val row = ConstraintLayout(ctx).apply {
            setPadding(ctx.dp(16), ctx.dp(16), ctx.dp(16), ctx.dp(16))
            addView(photoFrame, ConstraintLayout.LayoutParams(ctx.dp(64), ctx.dp(64)).apply {
                topToTop = PARENT
                bottomToBottom = PARENT
                startToStart = PARENT
            })
            addView(name, ConstraintLayout.LayoutParams(0, WRAP).apply {
                topToTop = PARENT
                startToEnd = photoFrame.id
                endToStart = fav.id
                marginStart = ctx.dp(14)
            })
            addView(category, ConstraintLayout.LayoutParams(WRAP, WRAP).apply {
                topToBottom = name.id
                startToStart = name.id
            })
            addView(price, ConstraintLayout.LayoutParams(WRAP, WRAP).apply {
                topToBottom = category.id
                startToStart = name.id
            })
            addView(fav, ConstraintLayout.LayoutParams(WRAP, WRAP).apply {
                topToTop = PARENT
                endToEnd = PARENT
            })
        }

        val card = MaterialCardView(ctx).apply {
            layoutParams = ViewGroup.MarginLayoutParams(MATCH, WRAP).apply { setMargins(0, ctx.dp(6), 0, ctx.dp(6)) }
            radius = ctx.dp(16).toFloat()
            cardElevation = ctx.dp(2).toFloat()
            addView(row, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        return VH(card, emoji, photo, name, category, price, fav)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = items[position]
        holder.emoji.text = p.emoji
        Images.load(p.imageUrl, holder.photo)
        holder.name.text = p.name
        holder.category.text = p.category
        holder.price.text = "${p.price} ₸"
        holder.fav.visibility = if (p.id in Cart.favorites) View.VISIBLE else View.INVISIBLE
        holder.card.setOnClickListener { onClick(p) }
        holder.card.setOnLongClickListener {
            onLong(p)
            true
        }
    }

    override fun getItemCount(): Int = items.size
}

// ===================== CART FRAGMENT (ListView + checkout form) =====================

data class CartRow(val product: Product, val qty: Int)

class CartFragment : Fragment() {
    private val rows = ArrayList<CartRow>()
    private val pickupId = View.generateViewId()
    private val deliveryId = View.generateViewId()
    private val payNowId = View.generateViewId()
    private val laterId = View.generateViewId()

    private lateinit var listAdapter: CartAdapter
    private lateinit var totalText: TextView
    private lateinit var emptyText: TextView
    private lateinit var summaryText: TextView
    private lateinit var modeGroup: RadioGroup
    private lateinit var payGroup: RadioGroup
    private lateinit var laterRadio: RadioButton
    private lateinit var deliveryBox: LinearLayout
    private lateinit var addressEdit: EditText
    private lateinit var districtSpinner: Spinner
    private lateinit var placeButton: MaterialButton

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()

        listAdapter = CartAdapter(ctx, rows) { p ->
            Cart.remove(p.id)
            refreshCart()
        }
        totalText = ctx.tv("", 18f, bold = true)
        emptyText = ctx.tv(tr("cart_empty"), color = ctx.textSecondary()).apply { gravity = Gravity.CENTER }
        summaryText = ctx.tv("", 16f)

        val listView = ListView(ctx).apply {
            adapter = listAdapter
            dividerHeight = 0
        }

        // Pickup or delivery
        modeGroup = RadioGroup(ctx).apply {
            orientation = RadioGroup.HORIZONTAL
            addView(RadioButton(ctx).apply { id = pickupId; text = tr("pickup") })
            addView(RadioButton(ctx).apply { id = deliveryId; text = tr("delivery") })
        }

        addressEdit = EditText(ctx).apply {
            hint = tr("street_hint")
            setSingleLine(true)
        }

        val districtNames = listOf(tr("choose_district")) + Delivery.districts.keys
        districtSpinner = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_item, districtNames)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = refreshSummary()
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }

        deliveryBox = ctx.column().apply {
            visibility = View.GONE
            addView(ctx.tv(tr("address_label"), bold = true), ctx.lp(top = 8))
            addView(addressEdit, ctx.lp(h = WRAP, top = 4))
            addView(ctx.tv(tr("district_label"), bold = true), ctx.lp(top = 8))
            addView(districtSpinner, ctx.lp(h = WRAP, top = 4))
        }

        // Payment: now or at pickup / on delivery
        laterRadio = RadioButton(ctx).apply { id = laterId; text = tr("pay_pickup") }
        payGroup = RadioGroup(ctx).apply {
            orientation = RadioGroup.HORIZONTAL
            addView(RadioButton(ctx).apply { id = payNowId; text = tr("pay_now") })
            addView(laterRadio)
        }
        payGroup.check(payNowId)

        placeButton = ctx.btn(tr("place_order")) { placeOrder() }
        val note = ctx.tv(tr("demo_note"), 12f, color = ctx.textSecondary())

        val form = ctx.column().apply {
            setPadding(0, ctx.dp(8), 0, ctx.dp(24))
            addView(ctx.tv(tr("how_get"), 16f, bold = true), ctx.lp(top = 8))
            addView(modeGroup, ctx.lp(h = WRAP, top = 4))
            addView(deliveryBox, ctx.lp(h = WRAP))
            addView(ctx.tv(tr("payment_label"), 16f, bold = true), ctx.lp(top = 16))
            addView(payGroup, ctx.lp(h = WRAP, top = 4))
            addView(summaryText, ctx.lp(h = WRAP, top = 16))
            addView(placeButton, ctx.lp(h = WRAP, top = 12))
            addView(note, ctx.lp(h = WRAP, top = 12))
        }

        val scroll = ScrollView(ctx).apply { addView(form) }

        val root = ctx.column().apply {
            setPadding(ctx.dp(16), ctx.dp(16), ctx.dp(16), 0)
            addView(totalText, ctx.lp(h = WRAP))
            addView(emptyText, ctx.lp(h = WRAP, top = 8))
            addView(listView, ctx.lp(h = ctx.dp(200), top = 8))
            addView(scroll, ctx.lp(h = 0, weight = 1f))
        }

        modeGroup.setOnCheckedChangeListener { _, _ -> onModeChanged() }
        modeGroup.check(pickupId)
        return root
    }

    override fun onResume() {
        super.onResume()
        Log.d(LOG_TAG, "CartFragment onResume")
        refreshCart()
    }

    private fun onModeChanged() {
        val delivery = modeGroup.checkedRadioButtonId == deliveryId
        deliveryBox.visibility = if (delivery) View.VISIBLE else View.GONE
        laterRadio.text = if (delivery) tr("pay_delivery") else tr("pay_pickup")
        refreshSummary()
    }

    private fun refreshCart() {
        if (!::listAdapter.isInitialized) return
        rows.clear()
        for (p in Repo.products) {
            val qty = Cart.quantities[p.id] ?: 0
            if (qty > 0) rows.add(CartRow(p, qty))
        }
        listAdapter.notifyDataSetChanged()
        emptyText.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        totalText.text = tr("items_total", Cart.total(rows.map { it.product }))
        placeButton.isEnabled = rows.isNotEmpty()
        refreshSummary()
    }

    private fun refreshSummary() {
        if (!::summaryText.isInitialized) return
        val items = Cart.total(rows.map { it.product })
        val delivery = modeGroup.checkedRadioButtonId == deliveryId
        var fee = 0
        val text = StringBuilder(tr("items_total", items))
        if (delivery) {
            val district = selectedDistrict()
            if (district == null) {
                text.append("\n").append(tr("choose_district_hint"))
            } else {
                val km = Delivery.districts[district] ?: 0.0
                fee = Delivery.fee(km)
                text.append("\n").append(tr("delivery_info", km, Delivery.minutes(km)))
                text.append("\n").append(tr("delivery_fee", fee))
            }
        }
        text.append("\n").append(tr("total_pay", items + fee))
        summaryText.text = text.toString()
    }

    private fun selectedDistrict(): String? {
        val pos = districtSpinner.selectedItemPosition
        return if (pos <= 0) null else Delivery.districts.keys.toList()[pos - 1]
    }

    private fun placeOrder() {
        val ctx = requireContext()
        val delivery = modeGroup.checkedRadioButtonId == deliveryId
        val address = addressEdit.text.toString().trim()
        val district = selectedDistrict()

        if (delivery) {
            if (address.isEmpty()) {
                addressEdit.error = tr("enter_address")
                return
            }
            if (district == null) {
                Toast.makeText(ctx, tr("choose_district"), Toast.LENGTH_SHORT).show()
                return
            }
        }

        val lines = rows.map { OrderLine(it.product.name, it.qty, it.product.price) }
        Orders.create(
            lines,
            delivery,
            if (delivery) address else "",
            district.orEmpty(),
            payGroup.checkedRadioButtonId == payNowId
        )
        Cart.quantities.clear()
        addressEdit.setText("")
        districtSpinner.setSelection(0)
        Toast.makeText(ctx, tr("order_placed"), Toast.LENGTH_SHORT).show()
        (activity as? MainActivity)?.showTab(Tab.ORDERS)
    }
}

// ListView adapter with a ViewHolder (RelativeLayout rows)
class CartAdapter(
    private val ctx: Context,
    private val items: List<CartRow>,
    private val onRemove: (Product) -> Unit
) : BaseAdapter() {

    class Holder(val root: View, val name: TextView, val info: TextView, val remove: Button)

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): Any = items[position]
    override fun getItemId(position: Int): Long = items[position].product.id

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val holder = (convertView?.tag as? Holder) ?: buildHolder().also { it.root.tag = it }
        val row = items[position]
        holder.name.text = "${row.product.emoji} ${row.product.name}"
        holder.info.text = "${row.qty} × ${row.product.price} ₸"
        holder.remove.setOnClickListener { onRemove(row.product) }
        return holder.root
    }

    private fun buildHolder(): Holder {
        val name = ctx.tv("", 16f, bold = true).apply { id = View.generateViewId() }
        val info = ctx.tv("", 14f, color = ctx.textSecondary()).apply { id = View.generateViewId() }
        val remove = Button(ctx).apply {
            id = View.generateViewId()
            text = "✕"
        }
        val root = RelativeLayout(ctx).apply {
            setPadding(ctx.dp(16), ctx.dp(12), ctx.dp(16), ctx.dp(12))
            addView(name, RelativeLayout.LayoutParams(WRAP, WRAP).apply {
                addRule(RelativeLayout.ALIGN_PARENT_START)
                addRule(RelativeLayout.ALIGN_PARENT_TOP)
                addRule(RelativeLayout.START_OF, remove.id)
            })
            addView(info, RelativeLayout.LayoutParams(WRAP, WRAP).apply {
                addRule(RelativeLayout.ALIGN_PARENT_START)
                addRule(RelativeLayout.BELOW, name.id)
            })
            addView(remove, RelativeLayout.LayoutParams(WRAP, WRAP).apply {
                addRule(RelativeLayout.ALIGN_PARENT_END)
                addRule(RelativeLayout.CENTER_VERTICAL)
            })
        }
        return Holder(root, name, info, remove)
    }
}

// ===================== ORDERS FRAGMENT =====================

class OrdersFragment : Fragment() {
    private lateinit var list: LinearLayout
    private lateinit var emptyText: TextView

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        emptyText = ctx.tv(tr("no_orders"), color = ctx.textSecondary())
        list = ctx.column()
        val scroll = ScrollView(ctx).apply { addView(list) }
        return ctx.column().apply {
            setPadding(ctx.dp(16), ctx.dp(16), ctx.dp(16), 0)
            addView(emptyText)
            addView(scroll, ctx.lp(h = 0, weight = 1f))
        }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        if (!::list.isInitialized) return
        val ctx = requireContext()
        list.removeAllViews()
        emptyText.visibility = if (Orders.list.isEmpty()) View.VISIBLE else View.GONE
        for (order in Orders.list) {
            list.addView(orderCard(ctx, order), ctx.lp(top = 8))
        }
    }

    private fun orderCard(ctx: Context, o: Order): View {
        val body = ctx.column().apply {
            setPadding(ctx.dp(16), ctx.dp(16), ctx.dp(16), ctx.dp(16))
            addView(ctx.tv(tr("order_number", o.id), 18f, bold = true))
            o.lines.forEach { addView(ctx.tv("${it.qty} × ${it.name}"), ctx.lp(top = 2)) }
            addView(ctx.tv(tr("order_total", o.total), 16f, bold = true, color = ctx.accentColor()), ctx.lp(top = 6))
            if (o.delivery) {
                addView(ctx.tv("🚚 ${o.address} (${o.district})"), ctx.lp(top = 6))
                addView(ctx.tv(tr("order_delivery", o.distanceKm, o.etaMinutes, o.deliveryFee)))
            } else {
                addView(ctx.tv(tr("order_pickup_addr", Shop.ADDRESS)), ctx.lp(top = 6))
            }
            val paymentText = when {
                o.payNow -> tr("paid_demo")
                o.delivery -> tr("pay_delivery")
                else -> tr("pay_pickup")
            }
            addView(ctx.tv(paymentText), ctx.lp(top = 6))
            addView(ctx.btn(tr("show_qr"), outlined = true) { showQr(ctx, o) }, ctx.lp(h = WRAP, top = 8))
        }
        return MaterialCardView(ctx).apply {
            radius = ctx.dp(16).toFloat()
            cardElevation = ctx.dp(2).toFloat()
            addView(body, FrameLayout.LayoutParams(MATCH, WRAP))
        }
    }

    // The seller (pickup) or courier (delivery) scans this code
    private fun showQr(ctx: Context, o: Order) {
        val image = ImageView(ctx).apply { setImageBitmap(makeQr("GEEKSHOP-ORDER-${o.id}", 512)) }
        val column = ctx.column().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(ctx.dp(20), ctx.dp(16), ctx.dp(20), ctx.dp(8))
            addView(image, LinearLayout.LayoutParams(ctx.dp(240), ctx.dp(240)))
            addView(ctx.tv(tr("order_number", o.id), 16f, bold = true).apply { gravity = Gravity.CENTER }, ctx.lp(top = 8))
            val hint = if (o.delivery) tr("qr_courier") else tr("qr_seller")
            addView(ctx.tv(hint).apply { gravity = Gravity.CENTER }, ctx.lp(top = 4))
        }
        AlertDialog.Builder(ctx)
            .setTitle(tr("order_code_title"))
            .setView(column)
            .setPositiveButton(tr("close"), null)
            .show()
    }
}

// ===================== ABOUT FRAGMENT (dark mode, language, nested Fragment) =====================

class AboutFragment : Fragment() {
    private val contactsTag = "contacts"
    private val contactsHolderId = View.generateViewId()
    private lateinit var toggleBtn: MaterialButton

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()

        val darkSwitch = SwitchCompat(ctx).apply {
            text = tr("dark_mode")
            isChecked = AppSettings.isDark(ctx)
            setOnCheckedChangeListener { _, checked -> AppSettings.setDark(ctx, checked) }
        }

        // Language choice: the activity is recreated so every screen shows the new language
        val langGroup = RadioGroup(ctx).apply {
            orientation = RadioGroup.HORIZONTAL
            val options = listOf("kk" to "Қазақша", "ru" to "Русский", "en" to "English")
            options.forEachIndexed { index, (code, label) ->
                addView(RadioButton(ctx).apply {
                    id = View.generateViewId()
                    text = label
                    tag = code
                    isChecked = Lang.code == code
                })
            }
        }
        langGroup.setOnCheckedChangeListener { group, checkedId ->
            val code = group.findViewById<RadioButton>(checkedId)?.tag as? String ?: return@setOnCheckedChangeListener
            if (code != Lang.code) {
                Lang.set(ctx, code)
                activity?.recreate()
            }
        }

        val hasContacts = childFragmentManager.findFragmentByTag(contactsTag) != null
        toggleBtn = ctx.btn(if (hasContacts) tr("hide_contacts") else tr("show_contacts"), outlined = true) {
            toggleContacts()
        }

        val contactsHolder = FrameLayout(ctx).apply { id = contactsHolderId }

        val content = ctx.column().apply {
            setPadding(ctx.dp(20), ctx.dp(20), ctx.dp(20), ctx.dp(20))
            addView(ctx.tv("🎲 GeekShop", 26f, bold = true))
            addView(ctx.tv(tr("about_text"), color = ctx.textSecondary()), ctx.lp(top = 8))
            addView(darkSwitch, ctx.lp(h = WRAP, top = 16))
            addView(ctx.tv(tr("language"), 16f, bold = true), ctx.lp(top = 16))
            addView(langGroup, ctx.lp(h = WRAP, top = 4))
            addView(ctx.tv(tr("contact"), 18f, bold = true), ctx.lp(top = 24))
            addView(toggleBtn, ctx.lp(h = WRAP, top = 8))
            addView(contactsHolder, ctx.lp(h = WRAP, top = 8))
        }
        return ScrollView(ctx).apply { addView(content) }
    }

    // add() shows the nested ContactsFragment, remove() hides it
    private fun toggleContacts() {
        val fm = childFragmentManager
        val existing = fm.findFragmentByTag(contactsTag)
        if (existing == null) {
            fm.beginTransaction().add(contactsHolderId, ContactsFragment(), contactsTag).commit()
            toggleBtn.text = tr("hide_contacts")
        } else {
            fm.beginTransaction().remove(existing).commit()
            toggleBtn.text = tr("show_contacts")
        }
    }
}

// Nested fragment with implicit Intents (phone, email, map)
class ContactsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        return ctx.column().apply {
            addView(ctx.btn(tr("call_shop"), outlined = true) {
                safeStart(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Shop.PHONE}")))
            }, ctx.lp(h = WRAP, top = 4))
            addView(ctx.btn(tr("write_us"), outlined = true) {
                safeStart(ctx, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Shop.EMAIL}")))
            }, ctx.lp(h = WRAP, top = 8))
            addView(ctx.btn(tr("show_map"), outlined = true) {
                safeStart(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(Shop.ADDRESS)}")))
            }, ctx.lp(h = WRAP, top = 8))
        }
    }
}

// ===================== PRODUCT DETAIL FRAGMENT (used on tablet and in DetailActivity) =====================

class ProductDetailFragment : Fragment() {
    companion object {
        private const val ARG_ID = "product_id"

        fun newInstance(id: Long): ProductDetailFragment =
            ProductDetailFragment().apply { arguments = Bundle().apply { putLong(ARG_ID, id) } }
    }

    private var productId = 0L
    private var cartCount: TextView? = null
    private var favButton: MaterialButton? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        productId = requireArguments().getLong(ARG_ID)
        val scroll = ScrollView(ctx)

        val p = Repo.find(productId)
        if (p == null) {
            scroll.addView(ctx.tv(tr("product_not_found")).apply { setPadding(ctx.dp(20), ctx.dp(20), ctx.dp(20), ctx.dp(20)) })
            return scroll
        }

        // Photo with emoji shown underneath while the picture loads or if it fails
        val photo = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = ctx.dp(16).toFloat()
                setColor(Color.argb(60, 94, 92, 230))
            }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            addView(ctx.tv(p.emoji, 64f).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(MATCH, MATCH))
            val img = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
            Images.load(p.imageUrl, img)
        }

        val countView = ctx.tv("", 15f)
        val favBtn = ctx.btn("", outlined = true) { toggleFavorite() }
        cartCount = countView
        favButton = favBtn

        val actions: List<Pair<String, () -> Unit>> = listOf(
            tr("call_seller") to {
                safeStart(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:${p.phone}")))
            },
            tr("send_email") to {
                safeStart(
                    ctx,
                    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${p.email}"))
                        .putExtra(Intent.EXTRA_SUBJECT, tr("email_subject", p.name))
                )
            },
            tr("show_map") to {
                safeStart(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(p.address)}")))
            },
            tr("search_web") to {
                safeStart(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(p.name)}")))
            },
            tr("share") to {
                safeStart(
                    ctx,
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "${p.name} — ${p.price} ₸"),
                        tr("share_title")
                    )
                )
            }
        )

        val column = ctx.column().apply {
            setPadding(ctx.dp(20), ctx.dp(20), ctx.dp(20), ctx.dp(24))
            addView(photo, ctx.lp(h = ctx.dp(220)))
            addView(ctx.tv(p.name, 24f, bold = true), ctx.lp(top = 16))
            addView(ctx.tv(p.category, color = ctx.textSecondary()))
            addView(ctx.tv("${p.price} ₸", 22f, bold = true, color = ctx.accentColor()))
            addView(ctx.tv(tr("description"), 16f, bold = true), ctx.lp(top = 16))
            addView(ctx.tv(p.description, 16f), ctx.lp(top = 4))
            addView(ctx.tv(tr("contact_section"), 16f, bold = true), ctx.lp(top = 16))
            addView(infoRow(ctx, tr("phone_label"), p.phone), ctx.lp(h = WRAP, top = 4))
            addView(infoRow(ctx, tr("email_label"), p.email), ctx.lp(h = WRAP, top = 4))
            addView(infoRow(ctx, tr("address_info"), p.address), ctx.lp(h = WRAP, top = 4))
            addView(countView, ctx.lp(h = WRAP, top = 16))
            addView(ctx.btn(tr("add_to_cart")) {
                Cart.add(p.id)
                Toast.makeText(ctx, tr("added_to_cart"), Toast.LENGTH_SHORT).show()
                refreshInfo()
            }, ctx.lp(h = WRAP, top = 8))
            addView(favBtn, ctx.lp(h = WRAP, top = 8))
            actions.forEach { (label, action) ->
                addView(ctx.btn(label, outlined = true, onClick = action), ctx.lp(h = WRAP, top = 8))
            }
        }

        scroll.addView(column)
        refreshInfo()
        return scroll
    }

    override fun onResume() {
        super.onResume()
        refreshInfo()
    }

    private fun toggleFavorite() {
        if (!Cart.favorites.add(productId)) Cart.favorites.remove(productId)
        refreshInfo()
    }

    private fun refreshInfo() {
        cartCount?.text = tr("in_cart", Cart.quantities[productId] ?: 0)
        favButton?.text = if (productId in Cart.favorites) tr("in_favorites") else tr("add_favorites")
    }

    private fun infoRow(ctx: Context, label: String, value: String): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(ctx.tv(label, bold = true), LinearLayout.LayoutParams(ctx.dp(90), WRAP))
            addView(ctx.tv(value), LinearLayout.LayoutParams(0, WRAP, 1f))
        }
}

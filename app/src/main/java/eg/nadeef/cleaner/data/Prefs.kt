package eg.nadeef.cleaner.data

import android.content.Context
import eg.nadeef.cleaner.text.Lang

/** Two small preferences: language and appearance. Nothing else is stored. */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("nadeef", Context.MODE_PRIVATE)

    var lang: Lang
        get() = Lang.from(sp.getString("lang", null))
        set(value) = sp.edit().putString("lang", value.code).apply()

    /** 0 = follow system, 1 = light, 2 = dark */
    var theme: Int
        get() = sp.getInt("theme", 0)
        set(value) = sp.edit().putInt("theme", value).apply()
}

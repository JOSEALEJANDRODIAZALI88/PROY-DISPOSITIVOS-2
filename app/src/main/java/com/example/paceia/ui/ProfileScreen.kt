package com.example.paceia.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.InputType
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.paceia.MainActivity
import com.example.paceia.auth.AuthResult
import com.example.paceia.auth.Profile
import com.example.paceia.auth.SupabaseConfig
import com.example.paceia.auth.Validators
import com.example.paceia.data.Bg
import com.example.paceia.paceApp
import java.io.ByteArrayOutputStream
import java.net.URL

class ProfileScreen(host: MainActivity) : BaseScreen(host) {
    private val app = host.paceApp
    private val auth = app.auth

    private lateinit var msg: TextView
    private lateinit var progress: android.widget.ProgressBar
    private lateinit var formBox: LinearLayout
    private lateinit var signedBox: LinearLayout
    private lateinit var emailInput: android.widget.EditText
    private lateinit var passInput: android.widget.EditText
    private lateinit var nameInput: android.widget.EditText
    private lateinit var profileName: android.widget.EditText
    private lateinit var emailLabel: TextView
    private lateinit var avatar: ImageView
    private var avatarUrl: String? = null
    private var busy = false
    private val buttons = ArrayList<android.widget.Button>()

    override fun build(): View {
        val (scroll, c) = ctx.page()
        c.addView(ctx.screenTitle("Perfil"))
        val privacy = ctx.card(true)
        privacy.addView(ctx.label("🔒 Tus datos de salud son tuyos", 15f, Pace.Success, true))
        privacy.addView(ctx.secondary("La cuenta solo guarda tu correo, tu nombre visible y una foto opcional. Pulso, GPS, actividades e informes PDF permanecen en este teléfono y nunca se envían. La app funciona completa sin cuenta y sin Internet."))
        c.addView(privacy)

        msg = ctx.label("", 13f, Pace.Error).apply { visibility = View.GONE }
        c.addView(msg)
        progress = android.widget.ProgressBar(ctx).apply { visibility = View.GONE }
        c.addView(progress)

        formBox = ctx.card()
        formBox.addView(ctx.heading("Cuenta"))
        emailInput = ctx.input("Correo electrónico", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        passInput = ctx.input("Contraseña (mínimo 8, letras y números)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        nameInput = ctx.input("Nombre visible (solo al crear cuenta)")
        formBox.addView(emailInput); formBox.addView(passInput); formBox.addView(nameInput)
        buttons.add(ctx.primaryButton("Iniciar sesión") { signIn() }.also { formBox.addView(it) })
        buttons.add(ctx.secondaryButton("Crear cuenta") { signUp() }.also { formBox.addView(it) })
        buttons.add(ctx.secondaryButton("Olvidé mi contraseña") { recover() }.also { formBox.addView(it) })
        c.addView(formBox)

        signedBox = ctx.card()
        signedBox.addView(ctx.heading("Tu perfil público"))
        avatar = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Foto de perfil"
            background = ctx.roundedBg(Pace.Bg, Pace.Border, 48)
            clipToOutline = true
        }
        signedBox.addView(avatar, LinearLayout.LayoutParams(ctx.dp(96), ctx.dp(96)))
        emailLabel = ctx.secondary("")
        signedBox.addView(emailLabel)
        profileName = ctx.input("Nombre visible")
        signedBox.addView(profileName)
        signedBox.addView(ctx.secondary("Es lo único que otros usuarios pueden ver de ti, junto con tu foto opcional."))
        buttons.add(ctx.secondaryButton("Elegir foto de perfil") { pickPhoto() }.also { signedBox.addView(it) })
        buttons.add(ctx.primaryButton("Guardar perfil") { saveProfile() }.also { signedBox.addView(it) })
        buttons.add(ctx.secondaryButton("Cerrar sesión") { signOut() }.also { signedBox.addView(it) })
        c.addView(signedBox)
        return scroll
    }

    override fun onShow() {
        if (!auth.configured) {
            showInfo("Supabase no está configurado en esta compilación (SUPABASE_URL y SUPABASE_ANON_KEY en local.properties). Todas las funciones locales siguen disponibles.")
        } else if (auth.sessionExpired && !auth.isSignedIn) {
            msg.showError("Tu sesión caducó. Inicia sesión de nuevo; tus datos locales no se han perdido.")
        } else msg.showError(null)
        render()
        if (auth.isSignedIn && auth.configured) loadProfile()
    }

    private fun showInfo(text: String) {
        msg.text = text
        msg.setTextColor(Pace.TextSecondary)
        msg.visibility = View.VISIBLE
    }

    private fun render() {
        val signed = auth.isSignedIn
        formBox.visibility = if (signed) View.GONE else View.VISIBLE
        signedBox.visibility = if (signed) View.VISIBLE else View.GONE
        emailLabel.text = auth.session()?.email ?: ""
    }

    private fun setBusy(b: Boolean) {
        busy = b
        progress.visibility = if (b) View.VISIBLE else View.GONE
        buttons.forEach { it.isEnabled = !b } // evita solicitudes duplicadas
    }

    private fun handle(res: AuthResult?, onSuccess: (String?) -> Unit = {}) {
        setBusy(false)
        when (res) {
            is AuthResult.Success -> { msg.showError(null); onSuccess(res.message); res.message?.let { host.toast(it) } }
            is AuthResult.Failure -> msg.showError(res.message)
            null -> msg.showError("Error inesperado.")
        }
        render()
    }

    private fun signIn() {
        if (busy) return
        val e = Validators.email(emailInput.text.toString()) ?: if (passInput.text.isEmpty()) "Introduce tu contraseña." else null
        if (e != null) { msg.showError(e); return }
        setBusy(true)
        Bg.run({ auth.signIn(emailInput.text.toString(), passInput.text.toString()) }) { r ->
            handle(r.getOrNull()) { passInput.setText(""); loadProfile() }
        }
    }

    private fun signUp() {
        if (busy) return
        val e = Validators.email(emailInput.text.toString()) ?: Validators.password(passInput.text.toString())
            ?: Validators.displayName(nameInput.text.toString())
        if (e != null) { msg.showError(e); return }
        setBusy(true)
        Bg.run({ auth.signUp(emailInput.text.toString(), passInput.text.toString(), nameInput.text.toString()) }) { r ->
            handle(r.getOrNull()) { passInput.setText(""); if (auth.isSignedIn) { cacheName(nameInput.text.toString().trim()); loadProfile() } }
        }
    }

    private fun recover() {
        if (busy) return
        val e = Validators.email(emailInput.text.toString())
        if (e != null) { msg.showError(e); return }
        setBusy(true)
        Bg.run({ auth.recoverPassword(emailInput.text.toString()) }) { r -> handle(r.getOrNull()) }
    }

    private fun signOut() {
        if (busy) return
        setBusy(true)
        Bg.run({ auth.signOut() }) {
            setBusy(false)
            cacheName(null)
            msg.showError(null)
            render()
            host.toast("Sesión cerrada. Tus datos locales siguen en el teléfono.")
        }
    }

    private fun loadProfile() {
        Bg.run({ auth.loadProfile() }) { r ->
            val (profile, err) = r.getOrNull() ?: Pair(null, AuthResult.Failure("Error al cargar el perfil."))
            if (err is AuthResult.Failure) {
                if (err.offline) showInfo("Sin conexión: se muestra el perfil guardado en el teléfono.") else msg.showError(err.message)
                render()
                return@run
            }
            applyProfile(profile)
        }
    }

    private fun applyProfile(p: Profile?) {
        render()
        if (p == null) return
        profileName.setText(p.displayName)
        cacheName(p.displayName)
        avatarUrl = p.avatarUrl
        p.avatarUrl?.let { loadAvatar(it) }
    }

    private fun cacheName(name: String?) {
        ctx.getSharedPreferences("profile_cache", android.content.Context.MODE_PRIVATE).edit().apply {
            if (name == null) remove("display_name") else putString("display_name", name)
        }.apply()
    }

    private fun saveProfile() {
        if (busy) return
        val e = Validators.displayName(profileName.text.toString())
        if (e != null) { msg.showError(e); return }
        setBusy(true)
        Bg.run({ auth.saveProfile(profileName.text.toString(), avatarUrl) }) { r ->
            handle(r.getOrNull()) { cacheName(profileName.text.toString().trim()) }
        }
    }

    private fun pickPhoto() {
        if (busy) return
        host.pickImage { uri -> if (uri != null) uploadPhoto(uri) }
    }

    private fun uploadPhoto(uri: Uri) {
        setBusy(true)
        Bg.run({
            val bmp = decodeScaled(uri) ?: throw IllegalStateException("No se pudo leer la imagen.")
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            val (url, err) = auth.uploadAvatar(out.toByteArray())
            Triple(bmp, url, err)
        }) { r ->
            setBusy(false)
            r.onSuccess { (bmp, url, err) ->
                if (err is AuthResult.Failure) { msg.showError(err.message); return@onSuccess }
                avatarUrl = url
                avatar.setImageBitmap(bmp)
                msg.showError(null)
                host.toast("Foto subida. Pulsa «Guardar perfil» para aplicarla.")
            }
            r.onFailure { msg.showError(it.message ?: "No se pudo subir la foto.") }
        }
    }

    private fun decodeScaled(uri: Uri): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        host.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / sample > 512 || opts.outHeight / sample > 512) sample *= 2
        val real = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = host.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, real) } ?: return null
        val side = minOf(raw.width, raw.height)
        val square = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
        return Bitmap.createScaledBitmap(square, 256, 256, true)
    }

    private fun loadAvatar(url: String) {
        if (!url.startsWith(SupabaseConfig.url)) return // solo se descargan fotos del propio proyecto
        Bg.run({ URL(url).openStream().use { BitmapFactory.decodeStream(it) } }) { r ->
            r.getOrNull()?.let { avatar.setImageBitmap(it) }
        }
    }
}

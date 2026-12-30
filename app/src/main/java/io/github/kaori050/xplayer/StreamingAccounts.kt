package io.github.kaori050.xplayer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import io.github.kaori050.xplayer.ThemedChip as FilterChip
import io.github.kaori050.xplayer.ThemedDialog as AlertDialog
import io.github.kaori050.xplayer.ThemedTextButton as TextButton
import io.github.kaori050.xplayer.SaturnText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.kaori050.xplayer.streaming.StreamHttp
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject

internal enum class Provider(val label:String,val authorization:String,val token:String,val profile:String) {
    SPOTIFY("Spotify","https://accounts.spotify.com/authorize","https://accounts.spotify.com/api/token","https://api.spotify.com/v1/me"),
    SOUNDCLOUD("SoundCloud","https://secure.soundcloud.com/authorize","https://secure.soundcloud.com/oauth/token","https://api.soundcloud.com/me");
    val redirect get()="io.github.kaori050.xplayer.oauth://callback/"+name.lowercase()
    fun header(token:String)=if(this==SPOTIFY) "Bearer $token" else "OAuth $token"
}

private class AccountVault(context:Context) {
    private val prefs=context.getSharedPreferences("accounts-encrypted-v1",Context.MODE_PRIVATE)
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey("saturn-oauth-v1",null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("saturn-oauth-v1",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
    }

    fun read(name:String):JSONObject? = prefs.getString(name,null)?.let { raw ->
        runCatching {
            val data=Base64.decode(raw,Base64.NO_WRAP)
            require(data.size>28)
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data.copyOfRange(0,12)))
            cipher.updateAAD(name.toByteArray())
            JSONObject(String(cipher.doFinal(data.copyOfRange(12,data.size)),Charsets.UTF_8))
        }.getOrNull()
    }

    fun write(name:String,data:JSONObject?) {
        val editor=prefs.edit()
        if(data==null) editor.remove(name)
        else {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,key())
            cipher.updateAAD(name.toByteArray())
            val bytes=cipher.iv+cipher.doFinal(data.toString().toByteArray(Charsets.UTF_8))
            editor.putString(name,Base64.encodeToString(bytes,Base64.NO_WRAP))
        }
        check(editor.commit())
    }
}

internal object Accounts {
    private val mutex=Mutex()
    private val http by lazy { StreamHttp.client.newBuilder().followRedirects(false).callTimeout(15,java.util.concurrent.TimeUnit.SECONDS).build() }
    private fun random()=url64(ByteArray(32).also { SecureRandom().nextBytes(it) })
    private fun url64(bytes:ByteArray)=Base64.encodeToString(bytes,Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    suspend fun begin(context:Context,provider:Provider,id:String,secret:String):Uri = withContext(Dispatchers.IO) {
        mutex.withLock {
            require(id.isNotBlank() && (provider==Provider.SPOTIFY || secret.isNotBlank()))
            val state=random()
            val verifier=random()
            val challenge=url64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
            AccountVault(context).write("pending:"+provider.name,JSONObject().put("id",id.trim())
                .put("secret",if(provider==Provider.SOUNDCLOUD) secret else "").put("state",state).put("verifier",verifier)
                .put("created",System.currentTimeMillis()))
            Uri.parse(provider.authorization).buildUpon()
                .appendQueryParameter("response_type","code").appendQueryParameter("client_id",id.trim())
                .appendQueryParameter("redirect_uri",provider.redirect).appendQueryParameter("state",state)
                .appendQueryParameter("code_challenge",challenge).appendQueryParameter("code_challenge_method","S256")
                .apply { if(provider==Provider.SPOTIFY) appendQueryParameter("scope","user-read-private") else appendQueryParameter("display","popup") }
                .build()
        }
    }

    private fun request(provider:Provider,credentials:JSONObject,fields:Map<String,String>):JSONObject {
        val form=FormBody.Builder().add("client_id",credentials.getString("id"))
        if(provider==Provider.SOUNDCLOUD) form.add("client_secret",credentials.getString("secret"))
        fields.forEach { (k,v) -> form.add(k,v) }
        return http.newCall(Request.Builder().url(provider.token).post(form.build()).build()).execute().use {
            if(!it.isSuccessful) throw java.io.IOException("Authorization rejected")
            JSONObject(it.body.string()).also { json -> require(json.getString("access_token").isNotBlank()) }
        }
    }

    private fun credentials(old:JSONObject,token:JSONObject):JSONObject=JSONObject()
        .put("id",old.getString("id")).put("secret",old.optString("secret"))
        .put("access",token.getString("access_token"))
        .put("refresh",token.optString("refresh_token").ifBlank { old.optString("refresh") })
        .put("expires",System.currentTimeMillis()+token.optLong("expires_in",3600).coerceIn(1,86400)*1000)

    suspend fun complete(context:Context,uri:Uri):Boolean=withContext(Dispatchers.IO) {
        mutex.withLock {
            val provider=Provider.entries.firstOrNull { it.redirect==uri.buildUpon().clearQuery().fragment(null).build().toString() }
                ?: return@withLock false
            val vault=AccountVault(context)
            val pending=vault.read("pending:"+provider.name) ?: return@withLock false
            if(System.currentTimeMillis()-pending.getLong("created") !in 0L..600_000L ||
                uri.getQueryParameter("state")!=pending.getString("state")) return@withLock false
            vault.write("pending:"+provider.name,null)
            val code=uri.getQueryParameter("code") ?: return@withLock false
            val token=request(provider,pending,mapOf("grant_type" to "authorization_code","code" to code,
                "redirect_uri" to provider.redirect,"code_verifier" to pending.getString("verifier")))
            vault.write(provider.name,credentials(pending,token))
            true
        }
    }

    private fun current(vault:AccountVault,provider:Provider,force:Boolean=false):JSONObject? {
        val old=vault.read(provider.name) ?: return null
        if(!force && old.getLong("expires")>System.currentTimeMillis()+30_000) return old
        val refresh=old.optString("refresh")
        if(refresh.isBlank()) return null
        val next=credentials(old,request(provider,old,mapOf("grant_type" to "refresh_token","refresh_token" to refresh)))
        vault.write(provider.name,next)
        return next
    }

    suspend fun status(context:Context,provider:Provider,online:Boolean):String=withContext(Dispatchers.IO) {
        mutex.withLock {
            val vault=AccountVault(context)
            val stored=vault.read(provider.name) ?: return@withLock tr(R.string.ui_not_connected_159)
            if(!online) return@withLock if(stored.getLong("expires")>System.currentTimeMillis()) tr(R.string.ui_connected_saved_161) else tr(R.string.ui_authorization_expired_check_connection_163)
            var data=current(vault,provider) ?: return@withLock tr(R.string.ui_reconnect_required_162)
            fun check(token:JSONObject)=http.newCall(Request.Builder().url(provider.profile)
                .header("Authorization",provider.header(token.getString("access"))).build()).execute().use { it.code }
            var code=check(data)
            if(code==401) {
                data=current(vault,provider,true) ?: return@withLock tr(R.string.ui_reconnect_required_162)
                code=check(data)
            }
            if(code in 200..299) tr(R.string.ui_connected_160) else if(code==401 || code==403) tr(R.string.ui_reconnect_required_162) else tr(R.string.ui_service_unavailable_164)
        }
    }

    suspend fun disconnect(context:Context,provider:Provider)=withContext(Dispatchers.IO) {
        mutex.withLock {
            val vault=AccountVault(context)
            if(provider==Provider.SOUNDCLOUD) runCatching {
                val data=current(vault,provider)
                if(data!=null) http.newCall(Request.Builder().url("https://api.soundcloud.com/disconnect")
                    .header("Authorization",provider.header(data.getString("access"))).post(FormBody.Builder().build()).build()).execute().close()
            }
            vault.write(provider.name,null)
            vault.write("pending:"+provider.name,null)
        }
    }
}

class OAuthCallbackActivity:ComponentActivity() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val uri=intent.data
        scope.launch {
            val ok=runCatching { uri!=null && Accounts.complete(applicationContext,uri) }.getOrDefault(false)
            Toast.makeText(this@OAuthCallbackActivity,if(ok) tr(R.string.ui_account_connected_167) else tr(R.string.ui_authorization_failed_166),Toast.LENGTH_LONG).show()
            finish()
        }
    }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}

@Composable
internal fun StreamingAccounts(close:()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var provider by remember { mutableStateOf(Provider.SPOTIFY) }
    var id by remember(provider) { mutableStateOf("") }
    var secret by remember(provider) { mutableStateOf("") }
    var message by remember(provider) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(provider) { message=runCatching { Accounts.status(context.applicationContext,provider,false) }.getOrDefault(tr(R.string.ui_connection_unavailable_165)) }
    AlertDialog(close,title={ Text(tr(R.string.ui_streaming_services_142)) },text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Provider.entries.forEach { p -> FilterChip(provider==p,{ if(!busy) provider=p },{ Text(p.label) }) }
            }
            Text(tr(R.string.ui_register_your_own_api_application_and_add_this_e_171))
            Text(provider.redirect)
            Text(if(provider==Provider.SPOTIFY) tr(R.string.ui_account_access_only_spotify_full_track_playback__172)
                else tr(R.string.ui_use_only_credentials_issued_to_you_account_acces_173))
            OutlinedTextField(id,{ id=it },label={ Text(tr(R.string.client_id)) },singleLine=true)
            if(provider==Provider.SOUNDCLOUD) OutlinedTextField(secret,{ secret=it },label={ Text(tr(R.string.client_secret)) },
                singleLine=true,visualTransformation=PasswordVisualTransformation())
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(message,Modifier.padding(vertical=8.dp))
            TextButton({
                busy=true
                scope.launch {
                    try {
                        val uri=Accounts.begin(context.applicationContext,provider,id,secret)
                        secret=""
                        context.startActivity(Intent(Intent.ACTION_VIEW,uri))
                        message=tr(R.string.ui_complete_authorization_in_your_browser_then_chec_170)
                    } catch(_:Exception) { message=tr(R.string.ui_authorization_failed_166) } finally { busy=false }
                }
            },enabled=!busy && id.isNotBlank() && (provider==Provider.SPOTIFY || secret.isNotBlank())) { Text(tr(R.string.ui_connect_156)) }
            TextButton({ busy=true; scope.launch {
                message=runCatching { Accounts.status(context.applicationContext,provider,true) }.getOrDefault(tr(R.string.ui_connection_unavailable_165))
                busy=false
            } },enabled=!busy) { Text(tr(R.string.ui_check_connection_157)) }
            TextButton({ busy=true; scope.launch {
                message=runCatching { Accounts.disconnect(context.applicationContext,provider); tr(R.string.ui_not_connected_159) }.getOrDefault(tr(R.string.ui_unable_to_disconnect_169))
                busy=false
            } },enabled=!busy) { Text(tr(R.string.ui_disconnect_158)) }
            if(provider==Provider.SPOTIFY) TextButton({
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://www.spotify.com/account/apps/"))) }
            }) { Text(tr(R.string.ui_manage_spotify_access_168)) }
        }
    },confirmButton={ TextButton(close) { Text(tr(R.string.ui_close_3)) } })
}

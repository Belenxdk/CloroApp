package com.example.cloroapp.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.cloroapp.model.*
import com.example.cloroapp.network.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.security.MessageDigest
import org.json.JSONObject
import org.json.JSONArray

class CloroRepository internal constructor(private val prefs: SharedPreferences, private val defaults: String) {
 constructor(context: Context) : this(
  context.getSharedPreferences("cloro_v2", Context.MODE_PRIVATE),
  context.assets.open("company_config.json").bufferedReader().use { it.readText() }
 )
 @Volatile var token=""
 var owner=""
 private var serviceUrl = ""
 private lateinit var service: ControlApi
 private fun remote(): ControlApi {
  if (serviceUrl != apiUrl) {
   service = controlApi(apiUrl) { token }
   serviceUrl = apiUrl
  }
  return service
 }
 val accounts = AccountRepository {
  check(!demo) { "Conecte la aplicación a Identity mediante Control" }
  remote()
 }
 private fun String.jsonBody() = toRequestBody("application/json".toMediaType())
 fun configText()=prefs.getString("config",defaults)!!
 fun saveConfig(text:String) { CompanyConfig(JSONObject(text)).validate();check(prefs.edit().putString("config",text).commit()) }
 fun defaults()=defaults
 private fun key()=if(demo)"local" else "http:$apiUrl:$owner"
 fun load():Snapshot=prefs.getString("snapshot:${key()}",null)?.let(Codec::decode) ?: Snapshot()
 fun save(s:Snapshot) { commit(s,null) }
 fun commit(s:Snapshot,event:JSONObject?) {
  val editor=prefs.edit().putString("snapshot:${key()}",Codec.encode(s))
  if(!demo && event!=null)editor.putString("queue:${key()}",JSONArray(pending()+event.toString()).toString())
  check(editor.commit()) { "No se pudo guardar localmente" }
 }
 var apiUrl:String
  get()=prefs.getString("api","http://10.0.2.2:8082")!!
  set(value) {
   require(Fields.server.error(value) == null) { "Dirección del servidor inválida" }
   val url = value.trim().toHttpUrl()
   prefs.edit().putString("api",url.toString().trimEnd('/')).apply()
  }
 var demo:Boolean
  get()=prefs.getBoolean("demo",true)
  set(value) { prefs.edit().putBoolean("demo",value).apply() }
 fun pending()=JSONArray(prefs.getString("queue:${key()}","[]")).strings()
 suspend fun flush() {
  for (event in pending()) {
   remote().event(event.jsonBody()).text()
   check(prefs.edit().putString("queue:${key()}", JSONArray(pending().filterNot { it == event }).toString()).commit())
  }
 }
 suspend fun authenticate(email: String, password: String, config: CompanyConfig): User {
  if (!demo) {
   token = ""
   val credentials = JSONObject().put("email", email.trim()).put("password", password)
   val response = JSONObject(remote().login(credentials.toString().jsonBody()).text())
   val user = response.getJSONObject("user").profile()
   owner = user.id
   token = response.getString("token")
   return user
  }
  val user = config.users.firstOrNull { it.email.equals(email.trim(), true) }
   ?: error("Correo o contraseña incorrectos")
  val hash = MessageDigest.getInstance("SHA-256").digest(("${user.id}:$password").toByteArray())
   .joinToString("") { "%02x".format(it) }
  require(hash == user.passwordHash) { "Correo o contraseña incorrectos" }
  owner = user.id
  return user
 }
 suspend fun logout() {
  try { if (!demo && token.isNotBlank()) remote().logout().text() }
  finally { token = "" }
 }
 suspend fun remoteConfig() = JSONObject(remote().config().text())
 suspend fun fetch() = Codec.decode(remote().snapshot().text())
 suspend fun generateRemote() { remote().simulate().text() }
 suspend fun savePoint(id: String?, barnId: String, name: String, location: String, type: String) {
  val body = JSONObject().put("barnId", barnId).put("name", name).put("location", location).put("type", type)
   .toString().jsonBody()
  (if (id == null) remote().createPoint(body) else remote().updatePoint(id, body)).text()
 }
 suspend fun archivePoint(id: String) { remote().archivePoint(id).text() }
 suspend fun uploadEvidence(point: String, file: File) {
  require(file.isFile && file.length() in 4L..2_000_000L) { "Imagen no disponible o de más de 2 MB" }
  val id = file.nameWithoutExtension
  val captured = id.substringBefore('-').toLong()
  val body = MultipartBody.Part.createFormData("image", file.name, file.asRequestBody("image/jpeg".toMediaType()))
  remote().uploadEvidence(point, id, captured.toString().toRequestBody("text/plain".toMediaType()), body).text()
 }
 suspend fun retrieveEvidence(point: String, folder: File) {
  val response = JSONArray(remote().evidence(point).text())
  check(folder.isDirectory || folder.mkdirs())
  response.mapObjects { it.getString("id") }.forEach { id ->
   require(id.matches(Regex("[a-zA-Z0-9-]{1,100}"))) { "Identificador de evidencia inválido" }
   val newFile = File(folder, "$id.jpg")
   if (!newFile.exists()) {
    val download = remote().image(point, id)
    if (!download.isSuccessful) throw download.failure()
    val temporary = File.createTempFile("evidence-", ".tmp", folder)
    try {
     checkNotNull(download.body()).use { body ->
      body.byteStream().use { input ->
       temporary.outputStream().use { output ->
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
         val size = input.read(buffer)
         if (size == -1) break
         total += size
         require(total <= 2_000_000) { "Tamaño de imagen inválido" }
         output.write(buffer, 0, size)
        }
        require(total >= 4) { "Imagen incompleta" }
       }
      }
     }
     java.io.RandomAccessFile(temporary, "r").use { image ->
      require(image.readUnsignedShort() == 0xffd8) { "Formato de imagen inválido" }
      image.seek(image.length() - 2)
      require(image.readUnsignedShort() == 0xffd9) { "Imagen JPEG incompleta" }
     }
     check(temporary.renameTo(newFile)) { "No se pudo guardar la imagen en este equipo" }
    } finally { temporary.delete() }
   }
  }
 }
 companion object {
  fun demoSnapshot(config:CompanyConfig):Snapshot {
   val now=System.currentTimeMillis();val names=listOf("Tanque principal","Línea de distribución","Bebedero galpón 1","Bebedero galpón 2")
   val points=(0 until 12).map { i->Point("P%02d".format(i+1),"F${i/4+1}",listOf("Granja Norte","Granja Centro","Granja Sur")[i/4],if(i%4==3)"Galpón 2" else "Galpón 1",names[i%4],"Sector ${i/4+1} · acceso ${i%4+1}",listOf("Tanque","Línea","Bebedero","Bebedero")[i%4]) }
   val values=listOf(4.0,2.5,1.5,5.5,3.5,6.5,4.2,3.8,4.6,2.8,5.0,3.0)
   return Snapshot(points,points.flatMapIndexed { i,p-> ((0..23).map { it*3600000L }+(1..30).map { it*86400000L }).mapIndexed { n,age->
    val value=if(n==0)values[i] else 3.5+((i+n)%12)*.1
    Reading("seed-${p.id}-$n",p.id,value,now-age,"Simulador",status=config.level(value,p.id).name,direction=config.direction(value,p.id),limits=config.limits(p.id))
   } },synced=now)
  }
 }
}

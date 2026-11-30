package com.farhan.calculatorvault

import android.app.*
import android.content.Intent
import androidx.core.content.FileProvider
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.CipherInputStream

class MainActivity:Activity(){
 private val bg=Color.rgb(18,18,20); private val card=Color.rgb(42,42,46); private val purple=Color.rgb(145,61,177); private val fg=Color.rgb(250,250,252); private val muted=Color.rgb(175,175,182)
 private fun dp(v:Int)= (v*resources.displayMetrics.density+0.5f).toInt()
 private lateinit var root:LinearLayout; private lateinit var display:TextView
 private var value=0.0; private var op=""; private var fresh=true; private var scientific=false; private var degrees=true; private val prefs by lazy{getSharedPreferences("vault_index",0)}; private val dir by lazy{File(filesDir,"vault").apply{mkdirs()}}; private var exportId=""
 private var pendingExternalFile:File?=null
 private var expression=""
 private val gateHandler=Handler(Looper.getMainLooper())
 private var menuTapCount=0
 private var lastMenuTap=0L
 private var gateArmed=false
 private val gateTimeout=Runnable{gateArmed=false;expression="";fresh=true;if(::display.isInitialized)display.text="0";Toast.makeText(this,"Timed out",Toast.LENGTH_SHORT).show()}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=bg;window.navigationBarColor=bg;window.decorView.systemUiVisibility=0;File(cacheDir,"vault_share").deleteRecursively();calculator()}
 override fun onResume(){super.onResume();pendingExternalFile?.let{it.delete();pendingExternalFile=null}}
 override fun onUserLeaveHint(){super.onUserLeaveHint();gateHandler.removeCallbacks(gateTimeout);gateArmed=false;menuTapCount=0;if(::root.isInitialized)calculator()}
 private fun bgd(c:Int)=GradientDrawable().apply{setColor(c);cornerRadius=dp(9).toFloat();setStroke(dp(1),Color.argb(28,255,255,255))}
 private fun txt(s:String,size:Float,color:Int=fg,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)typeface=Typeface.DEFAULT_BOLD}
 private fun btn(s:String,c:Int=card,action:()->Unit)=TextView(this).apply{text=s;textSize=16f;gravity=Gravity.CENTER;setTextColor(fg);typeface=Typeface.DEFAULT_BOLD;background=bgd(c);isClickable=true;minHeight=dp(48);includeFontPadding=true;setPadding(dp(4),dp(5),dp(4),dp(5));setOnClickListener{action()}}
 private fun base(title:String){root=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(8),dp(14),dp(10));setBackgroundColor(bg);fitsSystemWindows=true}
  val bar=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL};bar.addView(txt(title,18f,fg,true).apply{gravity=Gravity.CENTER_VERTICAL;includeFontPadding=true},LinearLayout.LayoutParams(0,dp(58),1f));bar.addView(btn("⋮"){menuTap()},LinearLayout.LayoutParams(dp(48),dp(46)));root.addView(bar)}
 private fun row(keys:List<String>,action:(String)->Unit){val r=LinearLayout(this);keys.forEach{k->val hot=k in listOf("+","−","×","÷","=","sin","cos","tan","log","ln","√","x²","^","asin","acos","atan");r.addView(btn(k,if(hot)Color.rgb(85,59,137)else card){action(k)},LinearLayout.LayoutParams(0,58,1f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})};root.addView(r)}
 private fun menuTap(){val now=android.os.SystemClock.elapsedRealtime();if(now-lastMenuTap>2500)menuTapCount=0;lastMenuTap=now;menuTapCount++;if(menuTapCount>=4){menuTapCount=0;gateHandler.removeCallbacks(gateTimeout);gateArmed=true;expression="";fresh=true;display.text="Timed out";gateHandler.postDelayed(gateTimeout,10000)}else{Toast.makeText(this,"",Toast.LENGTH_SHORT).show()}}
 private fun calculator(){
  root=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(8),dp(14),dp(10));setBackgroundColor(bg);fitsSystemWindows=true}
  val toolbar=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(dp(2),0,dp(2),0)}
  toolbar.addView(txt("▦",22f,fg,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(dp(42),dp(48)))
  toolbar.addView(btn("↶",Color.rgb(48,48,53)){},LinearLayout.LayoutParams(dp(42),dp(44)))
  toolbar.addView(btn("↷",Color.rgb(48,48,53)){},LinearLayout.LayoutParams(dp(42),dp(44)))
  toolbar.addView(btn(if(scientific)"Scientific⌄" else "Basic⌄",Color.rgb(48,48,53)){scientific=!scientific;calculator()},LinearLayout.LayoutParams(0,dp(44),1f))
  toolbar.addView(btn("☰",Color.rgb(48,48,53)){menuTap()},LinearLayout.LayoutParams(dp(48),dp(44)))
  root.addView(toolbar)
  val screen=LinearLayout(this).apply{orientation=1;setPadding(dp(12),dp(10),dp(12),dp(10));background=bgd(Color.rgb(42,42,46))}
  screen.addView(txt(if(scientific)"SCIENTIFIC MODE" else "BASIC MODE",10f,muted,true))
  display=txt("0",36f,fg).apply{gravity=Gravity.RIGHT or Gravity.BOTTOM;maxLines=3;setPadding(dp(4),dp(8),dp(4),dp(12));includeFontPadding=true}
  screen.addView(display,LinearLayout.LayoutParams(-1,0,1f))
  root.addView(screen,LinearLayout.LayoutParams(-1,0,1f).apply{setMargins(dp(2),dp(6),dp(2),dp(8))})
  val pad=GridLayout(this).apply{columnCount=4;rowCount=5;useDefaultMargins=false}
  val keys=arrayOf(
   arrayOf("AC","⌫","%","÷"),
   arrayOf("7","8","9","×"),
   arrayOf("4","5","6","−"),
   arrayOf("1","2","3","+"),
   arrayOf("0",".","±","")
  )
  for(r in 0..4)for(col in 0..3){
   if(r==4&&col==3)continue
   val k=keys[r][col]
   val action=when(k){"AC","⌫","%","÷","×","−","+","±"->k;else->k}
   val color=if(k in listOf("÷","×","−","+"))Color.rgb(62,62,68) else Color.rgb(48,48,53)
   val b=btn(k,color){key(action)}
   val lp=GridLayout.LayoutParams(GridLayout.spec(r,1f),GridLayout.spec(col,1f)).apply{width=0;height=dp(52);setMargins(dp(3),dp(3),dp(3),dp(3))}
   pad.addView(b,lp)
  }
  val eq=btn("=",Color.rgb(145,61,177)){key("=")}
  val eqLp=GridLayout.LayoutParams(GridLayout.spec(3,2),GridLayout.spec(3,1f)).apply{width=0;height=dp(110);setMargins(dp(3),dp(3),dp(3),dp(3))}
  pad.addView(eq,eqLp)
  root.addView(pad,LinearLayout.LayoutParams(-1,dp(286)))
  if(scientific){
   val sci=LinearLayout(this).apply{orientation=1}
   listOf(listOf(if(degrees)"DEG" else "RAD","sin","cos","tan"),listOf("asin","acos","atan","log"),listOf("ln","√","x²","^"),listOf("π","e","(",")")).forEach{ks->
    val rr=LinearLayout(this)
    ks.forEach{k->rr.addView(btn(k,Color.rgb(62,62,68)){if(k=="DEG"||k=="RAD"){degrees=!degrees;calculator()}else if(k=="π")append(Math.PI.toString())else if(k=="e")append(Math.E.toString())else if(k=="("||k==")")append(k)else unary(k)},LinearLayout.LayoutParams(0,dp(42),1f).apply{setMargins(dp(2),dp(2),dp(2),dp(2))})}
    sci.addView(rr)
   }
   root.addView(sci,1)
  }
  setContentView(root)
 }
 private fun append(s:String){if(fresh){expression="";display.text="";fresh=false};expression+=s;display.text=expression}
 private fun result(x:Double){if(!x.isFinite()){Toast.makeText(this,"Invalid operation",0).show();return};val out=if(x==x.toLong().toDouble())x.toLong().toString() else "%.9g".format(x);display.text=out;expression=out;fresh=true}
 private fun key(k:String){when(k){
 "AC"->{display.text="0";expression="";fresh=true;op=""}
 "⌫"->{if(fresh){expression=display.text.toString();fresh=false};expression=expression.dropLast(1);display.text=expression.ifBlank{"0"}}
 "±"->{val x=display.text.toString().toDoubleOrNull()?:0.0;result(-x)}
 "%"->{val x=display.text.toString().toDoubleOrNull()?:0.0;result(x/100.0)}
 "+","−","×","÷","^"->{if(display.text.toString().isNotBlank()&&display.text.toString()!="0"){if(fresh)expression=display.text.toString();if(expression.isNotEmpty()&&expression.last() in "+−×÷^")expression=expression.dropLast(1);expression+=k;display.text=expression;fresh=false}}
 "="->{if(gateArmed){if(expression=="0909"){gateHandler.removeCallbacks(gateTimeout);gateArmed=false;expression="";fresh=true;vault();return}else{gateHandler.removeCallbacks(gateTimeout);gateArmed=false;expression="";display.text="0";fresh=true;Toast.makeText(this,"Timed out",Toast.LENGTH_SHORT).show();return}};try{val answer=ExpressionParser(expression).parse();result(answer);op=""}catch(e:Exception){Toast.makeText(this,"Check the expression",0).show()}}
 else->{val current=display.text.toString();val lastSep=current.indexOfLast{it in "+−×÷^()"};if(k=="."&&current.substring(lastSep+1).contains("."))return;append(k)}
 }}
 private class ExpressionParser(private val s:String){
  private var p=0
  fun parse():Double{val v=add();if(p<s.length)throw IllegalArgumentException();return v}
  private fun add():Double{var v=mul();while(p<s.length){when(s[p]){'+'->{p++;v+=mul()};'−','-'->{p++;v-=mul()};else->return v}};return v}
  private fun mul():Double{var v=power();while(p<s.length){when(s[p]){'×','*'->{p++;v*=power()};'÷','/'->{p++;val d=power();if(d==0.0)throw ArithmeticException();v/=d};else->return v}};return v}
  private fun power():Double{var v=atom();if(p<s.length&&s[p]=='^'){p++;v=Math.pow(v,power())};return v}
  private fun atom():Double{if(p>=s.length)throw IllegalArgumentException();if(s[p]=='−'||s[p]=='-'){p++;return -atom()};if(s[p]=='('){p++;val v=add();if(p>=s.length||s[p]!=')')throw IllegalArgumentException();p++;return v};val st=p;while(p<s.length&&(s[p].isDigit()||s[p]=='.'))p++;if(st==p)throw IllegalArgumentException();return s.substring(st,p).toDouble()}
 }
 private fun unary(k:String){val x=display.text.toString().toDoubleOrNull()?:return;val a=if(degrees)Math.toRadians(x)else x;result(when(k){"sin"->kotlin.math.sin(a);"cos"->kotlin.math.cos(a);"tan"->kotlin.math.tan(a);"asin"->{val n=kotlin.math.asin(x);if(degrees)Math.toDegrees(n)else n};"acos"->{val n=kotlin.math.acos(x);if(degrees)Math.toDegrees(n)else n};"atan"->{val n=kotlin.math.atan(x);if(degrees)Math.toDegrees(n)else n};"log"->kotlin.math.log10(x);"ln"->kotlin.math.ln(x);"√"->kotlin.math.sqrt(x);"x²"->x*x;else->x})}
 private fun pin(){Toast.makeText(this,"Use the calculator access sequence",Toast.LENGTH_SHORT).show()}
 private fun vault(){base("PRIVATE VAULT");root.addView(txt("Encrypted locally • Offline",12f,muted).apply{setPadding(0,0,0,dp(10))})
  val actions=LinearLayout(this);listOf("＋ Media","＋ File","＋ Note").forEachIndexed{i,s->actions.addView(btn(s){if(i==2)note()else pick("*/*")},LinearLayout.LayoutParams(0,dp(48),1f).apply{setMargins(2,2,2,2)})};root.addView(actions)
  val scroll=ScrollView(this);val list=LinearLayout(this).apply{orientation=1};scroll.addView(list);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));val a=index()
  if(a.length()==0)list.addView(txt("Your vault is empty.",15f,muted).apply{setPadding(8,28,8,8)})
  for(i in 0 until a.length()){val o=a.getJSONObject(i);val id=o.getString("id");val name=o.optString("name","Vault item");val kind=o.optString("kind","file");val r=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;background=bgd(card);setPadding(8,5,8,5)};r.addView(txt(when(kind){"image"->"▧";"video"->"▷";"note"->"▤";else->"▣"},22f,purple,true),LinearLayout.LayoutParams(dp(34),dp(52)));r.addView(txt(name,13f,fg,true),LinearLayout.LayoutParams(0,52,1f));r.addView(btn("OPEN",purple){openItem(id,name,kind,o.optString("mime",""))},LinearLayout.LayoutParams(dp(62),dp(42)));r.setOnLongClickListener{menuItem(id,name,kind,o.optString("mime",""));true};list.addView(r,LinearLayout.LayoutParams(-1,dp(62)).apply{setMargins(0,dp(4),0,dp(4))})}
  root.addView(btn("Back to calculator"){calculator()},LinearLayout.LayoutParams(-1,dp(48)));setContentView(root)}
 private fun pick(type:String){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);this.type=type},41)}
 @Deprecated("Legacy picker callback") override fun onActivityResult(req:Int,res:Int,data:Intent?){super.onActivityResult(req,res,data);if(req==41&&res==-1)data?.data?.let{import(it)};if(req==42&&res==-1)data?.data?.let{uri->Thread{try{contentResolver.openOutputStream(uri)?.use{out->File(dir,"$exportId.bin").inputStream().use{enc->val iv=ByteArray(12);enc.read(iv);val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv));CipherInputStream(enc,c).use{it.copyTo(out)}}};runOnUiThread{Toast.makeText(this,"Exported",0).show()}}catch(e:Exception){runOnUiThread{Toast.makeText(this,"Export failed",0).show()}}}.start()}}
 private fun import(uri:Uri){Toast.makeText(this,"Importing…",0).show();Thread{try{val id=java.util.UUID.randomUUID().toString();val c=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,key())};contentResolver.openInputStream(uri)!!.use{src->FileOutputStream(File(dir,"$id.bin")).use{out->out.write(c.iv);CipherOutputStream(out,c).use{src.copyTo(it)}}};val name=queryName(uri)?: "Imported";val mime=contentResolver.getType(uri)?:"application/octet-stream";val kind=if(mime.startsWith("image/"))"image" else if(mime.startsWith("video/"))"video" else "file";runOnUiThread{val a=index();a.put(JSONObject().put("id",id).put("name",name).put("kind",kind).put("mime",mime));save(a);vault();Toast.makeText(this,"Encrypted and saved",0).show()}}catch(e:Exception){runOnUiThread{Toast.makeText(this,"Import failed",1).show()}}}.start()}
 private fun queryName(u:Uri):String?{contentResolver.query(u,null,null,null,null)?.use{c->val n=c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(c.moveToFirst()&&n>=0)return c.getString(n)};return null}
 private fun openItem(id:String,name:String,kind:String,mime:String){if(kind=="note"){viewNote(id,name);return}
  Toast.makeText(this,"Preparing media…",0).show()
  Thread{try{val ext=when{mime.contains("jpeg")->"jpg";mime.contains("png")->"png";mime.contains("mp4")->"mp4";mime.contains("webm")->"webm";else->"media"};val temp=File(cacheDir,"vault_share").apply{mkdirs()}.let{File(it,"$id.$ext")};val src=File(dir,"$id.bin").inputStream();val iv=ByteArray(12);if(src.read(iv)!=12)throw Exception("Invalid encrypted file");val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv));CipherInputStream(src,cipher).use{input->temp.outputStream().use{input.copyTo(it)}};runOnUiThread{
   try{val uri=FileProvider.getUriForFile(this,"${packageName}.fileprovider",temp);val type=if(mime.isBlank())"*/*" else mime;val intent=Intent(Intent.ACTION_VIEW).setDataAndType(uri,type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);if(intent.resolveActivity(packageManager)!=null){pendingExternalFile=temp;startActivity(intent)}else{temp.delete();Toast.makeText(this,"No compatible player or viewer is installed",1).show()}}
   catch(e:Exception){temp.delete();Toast.makeText(this,"Unable to open with another app",1).show()}
  }}catch(e:Exception){runOnUiThread{Toast.makeText(this,"Unable to decrypt or open this item",1).show()}}}.start()
 }
 private fun menuItem(id:String,n:String,k:String,m:String){AlertDialog.Builder(this).setTitle(n).setItems(arrayOf("Open","Rename","Export","Delete")){_,w->when(w){0->openItem(id,n,k,m);1->rename(id,n);2->export(id,n,m);3->delete(id)}}.show()}
 private fun export(id:String,n:String,m:String){exportId=id;startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type=if(m.isBlank())"*/*" else m;putExtra(Intent.EXTRA_TITLE,n)},42)}
 private fun rename(id:String,n:String){val e=EditText(this).apply{setText(n)};AlertDialog.Builder(this).setTitle("Rename").setView(e).setPositiveButton("Save"){_,_->val a=index();for(i in 0 until a.length())if(a.getJSONObject(i).optString("id")==id)a.getJSONObject(i).put("name",e.text.toString());save(a);vault()}.setNegativeButton("Cancel",null).show()}
 private fun note(){val e=EditText(this).apply{hint="Write a note";minLines=5;gravity=Gravity.TOP};AlertDialog.Builder(this).setTitle("New encrypted note").setView(e).setPositiveButton("Save"){_,_->if(e.text.isNotBlank()){val id=java.util.UUID.randomUUID().toString();encrypt(e.text.toString().toByteArray(),File(dir,"$id.bin"));val a=index();a.put(JSONObject().put("id",id).put("name","Note").put("kind","note").put("mime","text/plain"));save(a);vault()}}.setNegativeButton("Cancel",null).show()}
 private fun viewNote(id:String,n:String){val e=EditText(this).apply{setText(String(decrypt(File(dir,"$id.bin"))));minLines=5;gravity=Gravity.TOP};AlertDialog.Builder(this).setTitle(n).setView(e).setPositiveButton("Save"){_,_->encrypt(e.text.toString().toByteArray(),File(dir,"$id.bin"));Toast.makeText(this,"Saved",0).show()}.setNegativeButton("Close",null).show()}
 private fun delete(id:String){AlertDialog.Builder(this).setMessage("Permanently delete this vault item?").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->File(dir,"$id.bin").delete();val a=index();val b=JSONArray();for(i in 0 until a.length())if(a.getJSONObject(i).optString("id")!=id)b.put(a.getJSONObject(i));save(b);vault()}.show()}
 private fun privacy(){AlertDialog.Builder(this).setTitle("Storage & privacy").setMessage("Items are encrypted locally using Android Keystore. To unlock: tap the calculator menu four times, then enter 0909 and press = within 10 seconds. Android can still show this app and its storage in Settings. Clearing app data or uninstalling may delete the vault.").setPositiveButton("OK",null).show()}
 private fun index()=try{JSONArray(prefs.getString("items","[]"))}catch(e:Exception){JSONArray()};private fun save(a:JSONArray){prefs.edit().putString("items",a.toString()).apply()}
 private fun key():SecretKey{val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)};(ks.getKey("calculator_vault_aes",null) as? SecretKey)?.let{return it};val g=KeyGenerator.getInstance("AES","AndroidKeyStore");g.init(android.security.keystore.KeyGenParameterSpec.Builder("calculator_vault_aes",android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());return g.generateKey()}
 private fun encrypt(bytes:ByteArray,file:File){val c=Cipher.getInstance("AES/GCM/NoPadding").apply{init(Cipher.ENCRYPT_MODE,key())};FileOutputStream(file).use{it.write(c.iv);CipherOutputStream(it,c).use{out->out.write(bytes)}}}
 private fun decrypt(file:File):ByteArray{val input=file.inputStream();val iv=ByteArray(12);input.read(iv);val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,iv));return CipherInputStream(input,c).use{it.readBytes()}}
}
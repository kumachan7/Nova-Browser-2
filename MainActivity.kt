package com.example.novabrowser

import android.app.*
import android.os.Bundle
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var address: EditText
    private lateinit var tabsBar: LinearLayout
    private lateinit var host: FrameLayout
    private val pages = mutableListOf<WebView>()
    private var active = 0
    private val prefs by lazy { getSharedPreferences("nova", MODE_PRIVATE) }
    private fun current() = pages.getOrNull(active)
    private fun dp(n:Int) = (n*resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(17,24,39)
        window.navigationBarColor = Color.rgb(17,24,39)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(11,18,32)) }
        val top = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(5),dp(5),dp(5),dp(5)) }
        fun btn(s:String, action:()->Unit) = Button(this).apply {
            text=s; textSize=13f; isAllCaps=false; setTextColor(Color.WHITE)
            backgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(39,58,84))
            setPadding(dp(5),0,dp(5),0); setOnClickListener{action()}
        }
        top.addView(btn("‹"){ current()?.let{if(it.canGoBack())it.goBack()} }, LinearLayout.LayoutParams(dp(42),dp(48)))
        top.addView(btn("›"){ current()?.let{if(it.canGoForward())it.goForward()} }, LinearLayout.LayoutParams(dp(42),dp(48)))
        address=EditText(this).apply {
            singleLine=true; textSize=14f; setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY); hint="検索またはURL"
            imeOptions=EditorInfo.IME_ACTION_GO
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(90,120,155)))
            setOnEditorActionListener{_,_,_->navigate(text.toString());true}
        }
        top.addView(address,LinearLayout.LayoutParams(0,dp(46),1f))
        top.addView(btn("開く"){navigate(address.text.toString())},LinearLayout.LayoutParams(dp(58),dp(48)))
        root.addView(top)
        tabsBar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        root.addView(tabsBar)
        host=FrameLayout(this)
        root.addView(host,LinearLayout.LayoutParams(-1,0,1f))
        val bottom=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER}
        listOf<Pair<String,()->Unit>>(
            "＋" to {newTab("")}, "☆" to {saveBookmark()}, "★" to {showSaved()},
            "◷" to {showHistory()}, "↻" to {current()?.reload()}, "•••" to {menu()}
        ).forEach{(s,a)->bottom.addView(btn(s,a),LinearLayout.LayoutParams(0,dp(48),1f))}
        root.addView(bottom)
        setContentView(root)
        newTab("https://search.brave.com")
    }

    private fun createWeb():WebView = WebView(this).apply {
        settings.javaScriptEnabled=true
        settings.domStorageEnabled=true
        settings.databaseEnabled=true
        settings.loadsImagesAutomatically=true
        settings.javaScriptCanOpenWindowsAutomatically=true
        settings.setSupportMultipleWindows(false)
        settings.mediaPlaybackRequiresUserGesture=false
        settings.mixedContentMode=WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        webViewClient=object:WebViewClient(){
            override fun onPageFinished(view:WebView,url:String){
                if(view===current()) address.setText(url)
                drawTabs()
                addHistory(url,view.title?:url)
            }
        }
        webChromeClient=object:WebChromeClient(){
            override fun onCreateWindow(view:WebView?,isDialog:Boolean,isUserGesture:Boolean,resultMsg:android.os.Message?):Boolean{
                newTab("")
                val transport=resultMsg?.obj as? WebView.WebViewTransport ?: return false
                transport.webView=current(); resultMsg.sendToTarget(); return true
            }
        }
        setDownloadListener{url,ua,disposition,mime,_->
            try{
                val req=DownloadManager.Request(Uri.parse(url))
                req.setMimeType(mime); req.addRequestHeader("User-Agent",ua)
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                req.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS,URLUtil.guessFileName(url,disposition,mime))
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                Toast.makeText(this@MainActivity,"ダウンロードを開始しました",Toast.LENGTH_SHORT).show()
            }catch(_:Exception){Toast.makeText(this@MainActivity,"ダウンロードできません",Toast.LENGTH_SHORT).show()}
        }
    }
    private fun newTab(url:String){
        val w=createWeb(); pages.add(w); active=pages.lastIndex
        host.removeAllViews(); host.addView(w,FrameLayout.LayoutParams(-1,-1)); drawTabs()
        if(url.isNotBlank())w.loadUrl(url) else address.setText("")
    }
    private fun switchTab(i:Int){
        if(i !in pages.indices)return
        active=i; host.removeAllViews(); host.addView(pages[i],FrameLayout.LayoutParams(-1,-1))
        address.setText(pages[i].url?: ""); drawTabs()
    }
    private fun drawTabs(){
        if(!::tabsBar.isInitialized)return
        tabsBar.removeAllViews()
        pages.forEachIndexed{i,w->
            val b=Button(this).apply{
                text="${i+1} ${(w.title?: "新しいタブ").take(8)}"; textSize=10f; isAllCaps=false
                setTextColor(Color.WHITE)
                backgroundTintList=android.content.res.ColorStateList.valueOf(if(i==active)Color.rgb(49,83,125)else Color.rgb(28,42,64))
                setOnClickListener{switchTab(i)}
                setOnLongClickListener{closeTab(i);true}
            }
            tabsBar.addView(b,LinearLayout.LayoutParams(0,dp(36),1f))
        }
    }
    private fun closeTab(i:Int){
        if(pages.size<=1){pages[0].loadUrl("about:blank");address.setText("");return}
        pages.removeAt(i).destroy(); active=active.coerceAtMost(pages.lastIndex); switchTab(active)
    }
    private fun navigate(raw:String){
        val s=raw.trim(); if(s.isEmpty())return
        val u=when{
            s.startsWith("https://")||s.startsWith("http://")->s
            s.contains(" ")||!s.contains(".")->"https://search.brave.com/search?q="+Uri.encode(s)
            else->"https://$s"
        }
        current()?.loadUrl(u)
    }
    private fun saveBookmark(){
        val w=current()?:return; val u=w.url?:return
        val a=JSONArray(prefs.getString("bookmarks","[]"))
        a.put(JSONObject().put("title",w.title?:u).put("url",u))
        prefs.edit().putString("bookmarks",a.toString()).apply()
        Toast.makeText(this,"保存しました",Toast.LENGTH_SHORT).show()
    }
    private fun addHistory(url:String,title:String){
        if(url.startsWith("about:"))return
        val old=JSONArray(prefs.getString("history","[]")); val a=JSONArray()
        a.put(JSONObject().put("title",title).put("url",url))
        for(i in 0 until minOf(old.length(),149))a.put(old.getJSONObject(i))
        prefs.edit().putString("history",a.toString()).apply()
    }
    private fun showList(key:String,title:String){
        val a=JSONArray(prefs.getString(key,"[]")); val labels=ArrayList<String>(); val urls=ArrayList<String>()
        for(i in 0 until a.length()){val o=a.getJSONObject(i);labels.add(o.optString("title"));urls.add(o.optString("url"))}
        AlertDialog.Builder(this).setTitle(title).setItems(labels.toTypedArray()){_,i->current()?.loadUrl(urls[i])}
            .setNeutralButton("全削除"){_,_->prefs.edit().putString(key,"[]").apply()}.setNegativeButton("閉じる",null).show()
    }
    private fun showSaved()=showList("bookmarks","ブックマーク")
    private fun showHistory()=showList("history","閲覧履歴")
    private fun menu(){
        val opts=arrayOf("新しいタブ","このタブを閉じる","ページを共有","履歴を消去","アプリ名・アイコンの変更方法")
        AlertDialog.Builder(this).setTitle("メニュー").setItems(opts){_,i->when(i){
            0->newTab("")
            1->closeTab(active)
            2->{val u=current()?.url?:return@setItems;startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,u),"共有"))}
            3->prefs.edit().putString("history","[]").apply()
            4->AlertDialog.Builder(this).setMessage("アプリ名は AndroidManifest.xml の android:label、アイコンは app/src/main/res/drawable/ic_nova.xml を変更してください。").setPositiveButton("OK",null).show()
        }}.show()
    }
    @Deprecated("Deprecated")
    override fun onBackPressed(){val w=current();if(w?.canGoBack()==true)w.goBack()else super.onBackPressed()}
    override fun onDestroy(){pages.forEach{it.destroy()};super.onDestroy()}
}

const labels = `Home|首页|首頁
Albums|专辑|專輯
Library|音乐库|音樂庫
Liked songs|喜欢的歌曲|喜歡的歌曲
Recently played|最近播放|最近播放
Playlists|播放列表|播放清單
Playlist|播放列表|播放清單
Play Kids|播放 Kids 儿歌|播放 Kids 兒歌
This playlist is empty.|此播放列表为空。|此播放清單目前是空的。
New playlist|新建播放列表|新增播放清單
Create|创建|建立
Name|名称|名稱
Delete playlist|删除播放列表|刪除播放清單
Queue|播放队列|播放佇列
Now playing|正在播放|正在播放
Browse|浏览|瀏覽
Menu|菜单|選單
Album|专辑|專輯
Search songs, artists, albums|搜索歌曲、歌手、专辑|搜尋歌曲、歌手、專輯
Search|搜索|搜尋
Preview library|试听音乐库|試聽音樂庫
Preview|试听|試聽
Home Music|家庭音乐|家庭音樂
Connect|连接|連線
Sign out|退出登录|登出
Username|用户名|使用者名稱
Password|密码|密碼
Sign in|登录|登入
Sign in to your Navidrome library.|登录你的 Navidrome 音乐库。|登入你的 Navidrome 音樂庫。
Set OG_SERVER to your Navidrome HTTPS address and restart the web player.|将 OG_SERVER 设为 Navidrome HTTPS 地址，然后重启网页播放器。|將 OG_SERVER 設為 Navidrome HTTPS 位址，然後重新啟動網頁播放器。
Login failed. Check your username and password.|登录失败，请检查用户名和密码。|登入失敗，請檢查使用者名稱和密碼。
Session expired. Sign in again.|登录已过期，请重新登录。|登入已過期，請重新登入。
Could not reach the library. Check the server and try again.|无法连接音乐库，请检查服务器后重试。|無法連線至音樂庫，請檢查伺服器後再試。
This session keeps your queue, likes and playlists in this tab. Reloading clears them.|队列、喜欢的歌曲和播放列表仅保留在本标签页，刷新后清空。|佇列、喜歡的歌曲與播放清單僅保留在此分頁，重新整理後會清空。
Featured album|精选专辑|精選專輯
Recently added|最近添加|最近加入
View all|查看全部|查看全部
Play album|播放专辑|播放專輯
Play all|全部播放|全部播放
Add to queue|加入队列|加入佇列
Play next|下一首播放|接下來播放
Add to playlist|加入播放列表|加入播放清單
Added|已添加|已加入
Already added|已添加过|已加入過
More options|更多选项|更多選項
Shuffle|随机播放|隨機播放
Repeat|循环播放|循環播放
Repeat one|单曲循环|單曲循環
Pause|暂停|暫停
Play|播放|播放
Watch|观看|觀看
Listen|听歌|聽歌
Video|视频|影片
Full screen|全屏|全螢幕
Exit full screen|退出全屏|離開全螢幕
Video size|视频尺寸|影片尺寸
Fit|适应|符合
Fill|填满|填滿
Lyrics|歌词|歌詞
Lyrics on|歌词已开启|歌詞已開啟
Lyrics off|歌词已关闭|歌詞已關閉
Could not play this video.|无法播放这个视频。|無法播放這部影片。
Next|下一首|下一首
Previous|上一首|上一首
Back|返回|返回
Forward|前进|前進
Close|关闭|關閉
Clear|清空|清空
Language|语言|語言
Tracks|歌曲|歌曲
tracks|首歌|首歌
track|首歌|首歌
Song|歌曲|歌曲
Volume|音量|音量
Mute|静音|靜音
Unmute|取消静音|取消靜音
Seek|播放进度|播放進度
Like|喜欢|喜歡
Unlike|取消喜欢|取消喜歡
Move up|上移|上移
Move down|下移|下移
Remove|移除|移除
Loading…|正在加载…|正在載入…
Buffering…|正在缓冲…|正在緩衝…
Paused|已暂停|已暫停
Playback failed. Press play to retry.|播放失败，按播放重试。|播放失敗，按播放重試。
Select a song|请选择歌曲|請選擇歌曲
Try another search.|换个关键词试试。|請換個關鍵字。
No results|没有结果|沒有結果
No albums found|没有专辑|沒有專輯
No tracks in this album|专辑内没有歌曲|專輯內沒有歌曲
Like a song to keep it here.|点爱心将歌曲加入这里。|點愛心將歌曲加入這裡。
Your listening history will appear here.|播放记录会显示在这里。|播放紀錄會顯示在這裡。
Add songs using the track menu.|使用歌曲菜单添加歌曲。|使用歌曲選單加入歌曲。
Queue is empty|播放队列为空|播放佇列為空
Load more|加载更多|載入更多
Try again|重试|重試
Newest first|最新优先|最新優先
Album name|专辑名称|專輯名稱
Unknown artist|未知歌手|未知歌手
Original previews|原创试听|原創試聽
Play a preview or connect your home library.|播放试听片段，或连接家庭音乐库。|播放試聽片段，或連線至家庭音樂庫。
Playlist name already in use.|播放列表名称已存在。|播放清單名稱已存在。
Too many attempts. Try again later.|尝试过多，请稍后重试。|嘗試過多，請稍後重試。
End of queue|队列播放完毕|佇列播放完畢
`
  .trim()
  .split('\n')
  .map((row) => row.split('|'))
export const languages = ['English', '简体中文', '繁體中文']
const words = new Map(labels.map((row) => [row[0], row]))
let lang = 0
export function setLanguage(n) {
  lang = languages[n] ? n : 0
  document.documentElement.lang = ['en', 'zh-Hans', 'zh-Hant'][lang]
}
export const t = (key) => words.get(key)?.[lang] || key

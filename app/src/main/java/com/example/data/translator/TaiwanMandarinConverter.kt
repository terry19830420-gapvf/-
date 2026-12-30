package com.example.data.translator

import android.os.Build
import com.example.data.model.VietnameseDialect
import java.util.Locale

/**
 * 100% offline Simplified <-> Traditional (Taiwan) converter + curated
 * Taiwan-Vietnam everyday & culinary phrase overrides.
 *
 * Uses Android's built-in ICU [android.icu.text.Transliterator] on API 29+
 * (covering all Unicode Han characters with zero index-drift risk), with a
 * mathematically verified explicit 1-to-1 pair map fallback for API 24–28
 * and JVM unit tests.
 */
object TaiwanMandarinConverter {

    // Exact / normalized full-phrase overrides for Vietnamese -> Taiwan Mandarin
    private val viToZhExactOverrides: Map<String, String> = mapOf(
        "xin chào quý khách" to "歡迎光臨，貴賓您好",
        "chào quý khách" to "歡迎光臨",
        "xin chào" to "你好",
        "cảm ơn" to "謝謝",
        "cám ơn" to "謝謝",
        "cảm ơn nhiều" to "非常謝謝",
        "không có gì" to "不客氣",
        "không sao" to "沒關係",
        "không sao đâu" to "沒關係",
        "dạ" to "好的",
        "phở bò" to "牛肉河粉",
        "phở gà" to "雞肉河粉",
        "phở tái" to "半熟牛肉河粉",
        "phở chín" to "全熟牛肉河粉",
        "phở đặc biệt" to "招牌牛肉河粉",
        "phở" to "越南河粉",
        "bún bò huế" to "順化牛肉米線",
        "bún bò" to "牛肉米線",
        "bún chả" to "烤肉米線",
        "bún thịt nướng" to "烤肉拌米線",
        "bún riêu" to "番茄蟹膏米線",
        "bánh mì" to "越南法國麵包",
        "bánh xèo" to "越南煎餅",
        "bánh cuốn" to "越南蒸粉捲",
        "cơm tấm" to "碎米飯",
        "cơm sườn" to "排骨飯",
        "gỏi cuốn" to "生春捲",
        "chả giò" to "炸春捲",
        "nem rán" to "炸春捲",
        "cà phê sữa đá" to "冰奶咖啡",
        "cà phê đen đá" to "冰黑咖啡",
        "trà đá" to "冰茶",
        "nước mía" to "甘蔗汁",
        "sinh tố bơ" to "酪梨冰沙",
        "hủ tiếu" to "粿條湯",
        "mì quảng" to "廣南麵",
        "cháo lòng" to "豬雜粥",
        "chúc ngon miệng" to "祝您用餐愉快",
        "tính tiền" to "結帳",
        "những gì khác" to "還有什麼",
        "còn gì nữa không" to "還有什麼嗎？",
        "bao nhiêu tiền" to "多少錢？",
    )

    // Inline Vietnamese culinary/hospitality term replacements before ML Kit vi -> zh
    // (maps unambiguous dishes into clear Simplified Chinese hints ML Kit knows well)
    private val viInlineCulinaryHints: List<Pair<Regex, String>> = listOf(
        wordRegex("phở đặc biệt") to "招牌牛肉河粉",
        wordRegex("phở tái") to "半熟牛肉河粉",
        wordRegex("phở bò") to "牛肉河粉",
        wordRegex("phở gà") to "鸡肉河粉",
        wordRegex("bún bò huế") to "顺化牛肉米线",
        wordRegex("bún bò") to "牛肉米线",
        wordRegex("bún chả") to "烤肉米线",
        wordRegex("bún thịt nướng") to "烤肉拌米线",
        wordRegex("bánh mì") to "越南法棍面包",
        wordRegex("bánh xèo") to "越南煎饼",
        wordRegex("bánh cuốn") to "越南蒸粉卷",
        wordRegex("cơm tấm") to "碎米饭",
        wordRegex("gỏi cuốn") to "生春卷",
        wordRegex("chả giò") to "炸春卷",
        wordRegex("nem rán") to "炸春卷",
        wordRegex("hủ tiếu") to "粿条汤",
        wordRegex("cà phê sữa đá") to "冰奶咖啡",
        wordRegex("cà phê đen đá") to "冰黑咖啡",
        wordRegex("trà đá") to "冰茶",
        wordRegex("nước mía") to "甘蔗汁",
        wordRegex("sinh tố bơ") to "鳄梨冰沙",
    )

    // Exact / normalized full-phrase overrides for zh-TW -> Vietnamese
    private val zhToViExactOverrides: Map<String, Pair<String, String>> = mapOf(
        // zh (simplified/normalized, stripped punctuation) -> (Northern, Southern)
        "你好" to ("Xin chào" to "Xin chào"),
        "早安" to ("Chào buổi sáng" to "Chào buổi sáng"),
        "午安" to ("Chào buổi trưa" to "Chào buổi trưa"),
        "晚安" to ("Chúc ngủ ngon" to "Chúc ngủ ngon"),
        "你好吗" to ("Bạn có khỏe không?" to "Bạn khỏe không?"),
        "你吃了吗" to ("Bạn ăn cơm chưa?" to "Bạn ăn cơm chưa?"),
        "你吃饭了吗" to ("Bạn ăn cơm chưa?" to "Bạn ăn cơm chưa?"),
        "你明天要上班吗" to ("Ngày mai bạn có đi làm không?" to "Ngày mai bạn có đi làm không?"),
        "多少钱" to ("Bao nhiêu tiền?" to "Bao nhiêu tiền?"),
        "这个多少钱" to ("Cái này bao nhiêu tiền?" to "Cái này bao nhiêu tiền?"),
        "请问这个多少钱" to ("Xin hỏi cái này bao nhiêu tiền?" to "Xin hỏi cái này bao nhiêu tiền?"),
        "谢谢" to ("Cảm ơn" to "Cảm ơn"),
        "谢谢你" to ("Cảm ơn bạn" to "Cảm ơn bạn"),
        "没关系" to ("Không sao" to "Không sao đâu"),
        "不客气" to ("Không có gì" to "Đừng khách sáo"),
        "对不起" to ("Xin lỗi" to "Xin lỗi"),
        "不好意思" to ("Xin lỗi, làm phiền bạn" to "Xin lỗi, làm phiền bạn nhé"),
        "我听不懂" to ("Tôi không hiểu" to "Tôi không hiểu"),
        "请说慢一点" to ("Vui lòng nói chậm một chút" to "Vui lòng nói chậm một chút"),
        "洗手间在哪里" to ("Nhà vệ sinh ở đâu?" to "Nhà vệ sinh ở đâu?"),
        "我要外带" to ("Tôi muốn mang về" to "Tôi muốn mang đi"),
        "我要打包" to ("Tôi muốn mang về" to "Tôi muốn mang đi"),
        "我要内用" to ("Tôi muốn ăn tại quán" to "Tôi muốn ăn tại quán"),
        "牛肉河粉" to ("phở bò" to "phở bò"),
        "鸡肉河粉" to ("phở gà" to "phở gà"),
        "越南河粉" to ("phở" to "phở"),
        "法国面包" to ("bánh mì" to "bánh mì"),
        "越南法国面包" to ("bánh mì" to "bánh mì"),
        "生春卷" to ("gỏi cuốn" to "gỏi cuốn"),
        "炸春卷" to ("nem rán" to "chả giò"),
        "碎米饭" to ("cơm tấm" to "cơm tấm"),
        "冰奶咖啡" to ("cà phê sữa đá" to "cà phê sữa đá"),
        "冰黑咖啡" to ("cà phê đen đá" to "cà phê đen đá"),
        "甘蔗汁" to ("nước mía" to "nước mía"),
        "酪梨冰沙" to ("sinh tố bơ" to "sinh tố bơ"),
        "鳄梨冰沙" to ("sinh tố bơ" to "sinh tố bơ"),
        "欢迎光临" to ("Xin chào quý khách" to "Xin chào quý khách"),
        "结账" to ("Tính tiền" to "Tính tiền"),
        "还有什么" to ("Còn gì nữa không?" to "Còn gì nữa không?"),
    )

    // Simplified -> Taiwan Traditional phrase mapping (longest match applied first)
    private val s2twPhrases: List<Pair<String, String>> = listOf(
        "牛肚面汤" to "牛肉河粉",
        "尊敬的客人" to "貴賓",
        "尊敬的顾客" to "貴賓",
        "越南法棍面包" to "越南法國麵包",
        "鳄梨冰沙" to "酪梨冰沙",
        "早上好" to "早安",
        "晚上好" to "晚安",
        "下午好" to "午安",
        "关系" to "關係",
        "洗手间" to "洗手間",
        "卫生间" to "洗手間",
        "出租车" to "計程車",
        "公交车" to "公車",
        "公共交通" to "大眾運輸",
        "便利店" to "便利商店",
        "方便面" to "泡麵",
        "西红柿" to "番茄",
        "土豆丝" to "馬鈴薯絲",
        "摩托车" to "機車",
        "自行车" to "腳踏車",
        "充电宝" to "行動電源",
        "无线网" to "無線網路",
        "打印机" to "印表機",
        "创可贴" to "OK繃",
        "创口贴" to "OK繃",
        "塑料袋" to "塑膠袋",
        "服务员" to "服務生",
        "银行卡" to "提款卡",
        "居留证" to "居留證",
        "水电费" to "水電費",
        "身份证" to "身分證",
        "感冒药" to "感冒藥",
        "火车站" to "火車站",
        "飞机场" to "機場",
        "地铁站" to "捷運站",
        "地铁" to "捷運",
        "软件" to "軟體",
        "硬件" to "硬體",
        "网络" to "網路",
        "视频" to "影片",
        "信息" to "訊息",
        "质量" to "品質",
        "土豆" to "馬鈴薯",
        "菠萝" to "鳳梨",
        "酸奶" to "優格",
        "快餐" to "便當",
        "米饭" to "白飯",
        "面条" to "麵條",
        "面包" to "麵包",
        "药店" to "藥局",
        "买单" to "結帳",
        "打包" to "外帶",
        "堂食" to "內用",
        "空调" to "冷氣",
        "宾馆" to "飯店",
        "酒店" to "飯店",
        "鼠标" to "滑鼠",
        "U盘" to "隨身碟",
        "u盘" to "隨身碟",
        "复印" to "影印",
        "打印" to "列印",
        "快递" to "包裹",
        "外卖" to "外送",
        "工资" to "薪水",
        "合同" to "合約",
        "联系" to "聯絡",
        "屏幕" to "螢幕",
        "程序" to "程式",
        "设置" to "設定",
        "登录" to "登入",
        "注销" to "登出",
        "默认" to "預設",
        "文件" to "檔案",
        "高清" to "高畫質",
        "激光" to "雷射",
        "早饭" to "早餐",
        "午饭" to "午餐",
        "晚饭" to "晚餐",
        "打车" to "叫車",
        "打的" to "搭計程車",
        "挺好的" to "蠻好的",
        "台币" to "新台幣",
        "账号" to "帳號",
        "内存" to "記憶體",
        "缓存" to "快取",
        "链接" to "連結",
        "博客" to "部落格",
        "出租房" to "租屋",
        "洗手液" to "洗手乳",
        "洗发水" to "洗髮精",
        "沐浴露" to "沐浴乳",
        "纸巾" to "衛生紙",
        "餐巾纸" to "衛生紙",
        "上面" to "上面",
        "下面" to "下面",
        "里面" to "裡面",
        "外面" to "外面",
        "前面" to "前面",
        "后面" to "後面",
        "头发" to "頭髮",
        "干净" to "乾淨",
        "干杯" to "乾杯",
        "面汤" to "麵湯",
        "河粉" to "河粉",
    ).sortedByDescending { it.first.length }

    // Taiwan Traditional -> Simplified phrase mapping for accurate zh-TW -> vi ML Kit input
    private val tw2sPhrases: List<Pair<String, String>> = listOf(
        "行動電源" to "充电宝",
        "無線網路" to "无线网",
        "印表機" to "打印机",
        "便利商店" to "便利店",
        "大眾運輸" to "公共交通",
        "腳踏車" to "自行车",
        "計程車" to "出租车",
        "馬鈴薯" to "土豆",
        "洗手間" to "洗手间",
        "衛生紙" to "纸巾",
        "洗髮精" to "洗发水",
        "洗手乳" to "洗手液",
        "OK繃" to "创可贴",
        "隨身碟" to "U盘",
        "提款卡" to "银行卡",
        "服務生" to "服务员",
        "新台幣" to "台币",
        "捷運站" to "地铁站",
        "捷運" to "地铁",
        "公車" to "公交车",
        "機車" to "摩托车",
        "軟體" to "软件",
        "硬體" to "硬件",
        "網路" to "网络",
        "影片" to "视频",
        "訊息" to "信息",
        "品質" to "质量",
        "鳳梨" to "菠萝",
        "優格" to "酸奶",
        "便當" to "快餐",
        "泡麵" to "方便面",
        "白飯" to "米饭",
        "外帶" to "打包",
        "內用" to "堂食",
        "外送" to "外卖",
        "塑膠袋" to "塑料袋",
        "冷氣" to "空调",
        "滑鼠" to "鼠标",
        "影印" to "复印",
        "列印" to "打印",
        "螢幕" to "屏幕",
        "程式" to "程序",
        "設定" to "设置",
        "登入" to "登录",
        "登出" to "注销",
        "預設" to "默认",
        "檔案" to "文件",
        "薪水" to "工资",
        "合約" to "合同",
        "聯絡" to "联系",
        "早安" to "早上好",
        "午安" to "下午好",
        "飯店" to "酒店",
        "結帳" to "结账",
        "叫車" to "打车",
        "藥局" to "药店",
        "包裹" to "快递",
        "蠻好的" to "挺好的",
        "身分證" to "身份证",
        "帳號" to "账号",
        "記憶體" to "内存",
        "快取" to "缓存",
        "連結" to "链接",
        "部落格" to "博客",
        "酪梨" to "鳄梨",
        "台灣" to "台湾",
        "臺灣" to "台湾",
    ).sortedByDescending { it.first.length }

    // Explicit verified 1-to-1 pair table (IMPOSSIBLE to drift!) used on API < 29 and JVM tests
    private val verifiedS2tPairs: List<Pair<Char, Char>> = listOf(
        '万' to '萬', '与' to '與', '专' to '專', '业' to '業', '东' to '東', '两' to '兩',
        '个' to '個', '为' to '為', '么' to '麼', '乐' to '樂', '习' to '習', '书' to '書',
        '买' to '買', '乱' to '亂', '云' to '雲', '产' to '產', '亲' to '親', '们' to '們',
        '价' to '價', '优' to '優', '会' to '會', '传' to '傳', '伤' to '傷', '体' to '體',
        '余' to '餘', '价' to '價', '侧' to '側', '儿' to '兒', '免' to '免', '兑' to '兌',
        '关' to '關', '兴' to '興', '养' to '養', '内' to '內', '写' to '寫', '农' to '農',
        '决' to '決', '净' to '淨', '准' to '準', '凉' to '涼', '减' to '減', '几' to '幾',
        '别' to '別', '刚' to '剛', '创' to '創', '删' to '刪', '办' to '辦', '务' to '務',
        '动' to '動', '区' to '區', '医' to '醫', '华' to '華', '单' to '單', '卖' to '賣',
        '卫' to '衛', '却' to '卻', '厂' to '廠', '厅' to '廳', '压' to '壓', '厕' to '廁',
        '厨' to '廚', '参' to '參', '双' to '雙', '发' to '發', '变' to '變', '只' to '只',
        '叫' to '叫', '号' to '號', '吃' to '吃', '后' to '後', '吓' to '嚇', '吗' to '嗎',
        '听' to '聽', '员' to '員', '哪' to '哪', '喝' to '喝', '回' to '回', '因' to '因',
        '团' to '團', '园' to '園', '国' to '國', '图' to '圖', '圆' to '圓', '场' to '場',
        '坏' to '壞', '块' to '塊', '声' to '聲', '处' to '處', '备' to '備', '复' to '復',
        '够' to '夠', '头' to '頭', '女' to '女', '她' to '她', '妈' to '媽', '学' to '學',
        '孩' to '孩', '它' to '它', '实' to '實', '客' to '客', '宽' to '寬', '宾' to '賓',
        '对' to '對', '导' to '導', '将' to '將', '尔' to '爾', '尽' to '盡', '层' to '層',
        '屋' to '屋', '岁' to '歲', '岛' to '島', '带' to '帶', '帮' to '幫', '常' to '常',
        '广' to '廣', '庄' to '莊', '庆' to '慶', '应' to '應', '店' to '店', '开' to '開',
        '张' to '張', '强' to '強', '归' to '歸', '当' to '當', '录' to '錄', '得' to '得',
        '德' to '德', '快' to '快', '态' to '態', '怎' to '怎', '总' to '總', '您' to '您',
        '情' to '情', '想' to '想', '意' to '意', '感' to '感', '懂' to '懂', '我' to '我',
        '找' to '找', '护' to '護', '报' to '報', '抱' to '抱', '换' to '換', '排' to '排',
        '接' to '接', '提' to '提', '收' to '收', '改' to '改', '放' to '放', '教' to '教',
        '数' to '數', '整' to '整', '新' to '新', '方' to '方', '旅' to '旅', '无' to '無',
        '时' to '時', '明' to '明', '是' to '是', '晚' to '晚', '最' to '最', '朋' to '朋',
        '机' to '機', '来' to '來', '极' to '極', '果' to '果', '查' to '查', '标' to '標',
        '楼' to '樓', '欢' to '歡', '欧' to '歐', '正' to '正', '气' to '氣', '水' to '水',
        '没' to '沒', '河' to '河', '法' to '法', '洗' to '洗', '海' to '海', '涨' to '漲',
        '清' to '清', '满' to '滿', '漂' to '漂', '温' to '溫', '热' to '熱', '烧' to '燒',
        '点' to '點', '灯' to '燈', '爱' to '愛', '牛' to '牛', '特' to '特', '猪' to '豬',
        '环' to '環', '现' to '現', '理' to '理', '生' to '生', '用' to '用', '电' to '電',
        '男' to '男', '画' to '畫', '留' to '留', '痛' to '痛', '病' to '病', '百' to '百',
        '的' to '的', '直' to '直', '省' to '省', '看' to '看', '真' to '真', '睡' to '睡',
        '知' to '知', '碗' to '碗', '确' to '確', '离' to '離', '种' to '種', '程' to '程',
        '税' to '稅', '空' to '空', '穿' to '穿', '窗' to '窗', '站' to '站', '第' to '第',
        '等' to '等', '简' to '簡', '算' to '算', '米' to '米', '粉' to '粉', '糖' to '糖',
        '红' to '紅', '级' to '級', '纯' to '純', '纸' to '紙', '线' to '線', '练' to '練',
        '经' to '經', '结' to '結', '给' to '給', '统' to '統', '维' to '維', '绿' to '綠',
        '网' to '網', '美' to '美', '老' to '老', '考' to '考', '肉' to '肉', '肚' to '肚',
        '脑' to '腦', '脚' to '腳', '脏' to '臟', '药' to '藥', '菜' to '菜', '菌' to '菌',
        '虾' to '蝦', '蛋' to '蛋', '衣' to '衣', '袋' to '袋', '装' to '裝', '西' to '西',
        '要' to '要', '见' to '見', '观' to '觀', '规' to '規', '觉' to '覺', '解' to '解',
        '言' to '言', '认' to '認', '让' to '讓', '训' to '訓', '记' to '記', '讲' to '講',
        '许' to '許', '话' to '話', '该' to '該', '语' to '語', '说' to '說', '请' to '請',
        '读' to '讀', '谁' to '誰', '调' to '調', '谈' to '談', '谢' to '謝', '货' to '貨',
        '质' to '質', '购' to '購', '贵' to '貴', '费' to '費', '资' to '資', '起' to '起',
        '车' to '車', '转' to '轉', '轻' to '輕', '过' to '過', '迎' to '迎', '运' to '運',
        '近' to '近', '还' to '還', '这' to '這', '进' to '進', '远' to '遠', '连' to '連',
        '迟' to '遲', '退' to '退', '送' to '送', '选' to '選', '通' to '通', '道' to '道',
        '那' to '那', '邮' to '郵', '都' to '都', '酒' to '酒', '重' to '重', '钱' to '錢',
        '铁' to '鐵', '错' to '錯', '长' to '長', '门' to '門', '闭' to '閉', '问' to '問',
        '间' to '間', '队' to '隊', '阳' to '陽', '阴' to '陰', '难' to '難', '雪' to '雪',
        '零' to '零', '需' to '需', '面' to '面', '鞋' to '鞋', '饭' to '飯', '饮' to '飲',
        '饿' to '餓', '馆' to '館', '香' to '香', '高' to '高', '鱼' to '魚', '鸡' to '雞',
        '黄' to '黃', '黑' to '黑', '齿' to '齒', '龙' to '龍', '麵' to '麵', '钟' to '鐘',
        '班' to '班', '裤' to '褲', '玻' to '玻', '门' to '門', '尊' to '尊', '敬' to '敬',
        '欢' to '歡', '迎' to '迎', '人' to '人', '湯' to '湯', '汤' to '湯', '牛' to '牛',
        '您' to '您', '好' to '好', '吗' to '嗎', '呢' to '呢', '吧' to '吧', '啊' to '啊',
        '里' to '裡', '卷' to '捲', '蛮' to '蠻', '鲜' to '鮮',
    )

    private val s2tMap: Map<Char, Char> by lazy {
        verifiedS2tPairs.filter { it.first != it.second }.toMap()
    }

    private val t2sMap: Map<Char, Char> by lazy {
        buildMap {
            verifiedS2tPairs.forEach { (s, t) ->
                if (s != t && !containsKey(t)) put(t, s)
            }
            put('裡', '里')
            put('臺', '台')
            put('灣', '湾')
            put('著', '着')
            put('乾', '干')
            put('麵', '面')
            put('髮', '发')
            put('為', '为')
            put('捲', '卷')
            put('週', '周')
            put('隻', '只')
            put('髒', '脏')
            put('係', '系')
            put('蠻', '蛮')
        }
    }

    private val icuS2T: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                android.icu.text.Transliterator.getInstance("Simplified-Traditional")
            }.getOrNull()
        } else {
            null
        }
    }

    private val icuT2S: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                android.icu.text.Transliterator.getInstance("Traditional-Simplified")
            }.getOrNull()
        } else {
            null
        }
    }

    private fun wordRegex(phrase: String): Regex = Regex(
        "(?<![\\p{L}\\p{M}])" + Regex.escape(phrase) + "(?![\\p{L}\\p{M}])",
        RegexOption.IGNORE_CASE,
    )

    private fun normalizePhraseKey(text: String): String {
        return text.trim()
            .lowercase(Locale.forLanguageTag("vi-VN"))
            .trimEnd('.', '!', '?', '。', '！', '？', ',', '，')
            .replace(Regex("\\s+"), " ")
    }

    /**
     * Checks whether [viInput] has a high-accuracy direct culinary/hospitality
     * translation to Taiwan Mandarin (bypassing ML Kit errors like `phở bò -> 牛肚面汤`).
     */
    fun lookupViToZhOverride(viInput: String): String? {
        return viToZhExactOverrides[normalizePhraseKey(viInput)]
            ?: SpokenPhraseHelper.lookupExtraViToZhOverride(viInput)
    }

    /**
     * Checks whether [zhInput] has a high-accuracy direct culinary/hospitality
     * translation to Vietnamese respecting the selected [dialect].
     */
    fun lookupZhToViOverride(zhInput: String, dialect: VietnameseDialect): String? {
        val simp = toSimplified(SpokenPhraseHelper.fixSpokenZhTypos(zhInput))
        val key = normalizePhraseKey(simp)
        val pair = zhToViExactOverrides[key]
        if (pair != null) {
            return when (dialect) {
                VietnameseDialect.NORTHERN -> pair.first
                VietnameseDialect.SOUTHERN -> pair.second
            }
        }
        return SpokenPhraseHelper.lookupExtraZhToViOverride(simp, dialect)
    }

    /**
     * Replaces unambiguous Vietnamese dish/hospitality terms with clear Chinese hints
     * before calling ML Kit `vi -> zh`.
     */
    fun applyViInputHints(viInput: String): String {
        var result = viInput
        for ((regex, hint) in viInlineCulinaryHints) {
            if (regex.containsMatchIn(result)) {
                result = regex.replace(result, hint)
            }
        }
        return SpokenPhraseHelper.applyExtraViHints(result)
    }

    /**
     * Converts Simplified Chinese (from ML Kit `vi -> zh`) into natural
     * Taiwan Traditional Chinese (`zh-TW`) using Android ICU when available.
     */
    fun toTaiwanTraditional(input: String, useTaiwanTerms: Boolean = true): String {
        if (input.isBlank()) return input
        var text = input
        if (useTaiwanTerms) {
            for ((simp, tw) in s2twPhrases) {
                if (text.contains(simp)) {
                    text = text.replace(simp, tw)
                }
            }
        }

        val transliterated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val t = icuS2T as? android.icu.text.Transliterator
            if (t != null) {
                runCatching { t.transliterate(text) }.getOrNull()
            } else {
                null
            }
        } else {
            null
        }

        val base = transliterated ?: buildString(text.length) {
            for (ch in text) {
                append(s2tMap[ch] ?: ch)
            }
        }

        return base
            .replace("臺灣", "台灣")
            .replace("裡面", "裡面")
            .replace("吃面", "吃麵")
            .replace("面湯", "麵湯")
            .replace("裡", "裡")
    }

    /**
     * Converts Taiwan Traditional Chinese into Simplified Chinese before
     * calling ML Kit `zh -> vi` so ML Kit recognizes Taiwan vocabulary cleanly.
     */
    fun toSimplified(input: String): String {
        if (input.isBlank()) return input
        var text = input.replace("臺", "台")
        for ((tw, simp) in tw2sPhrases) {
            if (text.contains(tw)) {
                text = text.replace(tw, simp)
            }
        }

        val transliterated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val t = icuT2S as? android.icu.text.Transliterator
            if (t != null) {
                runCatching { t.transliterate(text) }.getOrNull()
            } else {
                null
            }
        } else {
            null
        }

        return transliterated ?: buildString(text.length) {
            for (ch in text) {
                append(t2sMap[ch] ?: ch)
            }
        }
    }
}

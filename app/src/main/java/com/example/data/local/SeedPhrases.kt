package com.example.data.local

object SeedPhrases {
    val defaultPhrases: List<PhrasebookEntity> = listOf(
        // 打招呼 / Greeting
        PhrasebookEntity(
            categoryKey = "greeting",
            zhTwText = "你好，請問怎麼稱呼？",
            viText = "Xin chào, xin hỏi tôi nên gọi bạn là gì?",
            note = "禮貌初次見面"
        ),
        PhrasebookEntity(
            categoryKey = "greeting",
            zhTwText = "不好意思，麻煩你了。",
            viText = "Xin lỗi, làm phiền bạn nhé.",
            note = "台灣最常用禮貌語"
        ),
        PhrasebookEntity(
            categoryKey = "greeting",
            zhTwText = "沒關係，不要客氣。",
            viText = "Không có gì, đừng khách sáo nhé.",
        ),
        PhrasebookEntity(
            categoryKey = "greeting",
            zhTwText = "請說慢一點，我可以再聽一次嗎？",
            viText = "Vui lòng nói chậm hơn một chút, tôi có thể nghe lại lần nữa không?",
        ),
        PhrasebookEntity(
            categoryKey = "greeting",
            zhTwText = "早安，今天辛苦了！",
            viText = "Chào buổi sáng, hôm nay bạn vất vả rồi!",
        ),
        // 交通問路 / Transit
        PhrasebookEntity(
            categoryKey = "transit",
            zhTwText = "請問最近的捷運站在哪裡？",
            viText = "Xin hỏi ga tàu điện ngầm gần nhất ở đâu?",
        ),
        PhrasebookEntity(
            categoryKey = "transit",
            zhTwText = "我要搭計程車去火車站。",
            viText = "Tôi muốn đi taxi đến ga xe lửa.",
        ),
        PhrasebookEntity(
            categoryKey = "transit",
            zhTwText = "請在這裡靠邊停車，謝謝。",
            viText = "Vui lòng dừng xe bên lề ở đây, cảm ơn.",
        ),
        PhrasebookEntity(
            categoryKey = "transit",
            zhTwText = "從這裡坐公車大概要多久？",
            viText = "Đi xe buýt từ đây mất khoảng bao lâu?",
        ),
        PhrasebookEntity(
            categoryKey = "transit",
            zhTwText = "請問往右轉還是直走？",
            viText = "Xin hỏi rẽ phải hay đi thẳng?",
        ),
        // 餐飲購物 / Dining & Shopping
        PhrasebookEntity(
            categoryKey = "dining",
            zhTwText = "請問這個多少錢？",
            viText = "Xin hỏi cái này bao nhiêu tiền?",
        ),
        PhrasebookEntity(
            categoryKey = "dining",
            zhTwText = "我要外帶，不要塑膠袋。",
            viText = "Tôi muốn mang đi, không cần túi nilon.",
        ),
        PhrasebookEntity(
            categoryKey = "dining",
            zhTwText = "我們內用，可以結帳了嗎？",
            viText = "Chúng tôi ăn tại quán, tính tiền giúp nhé.",
        ),
        PhrasebookEntity(
            categoryKey = "dining",
            zhTwText = "不要香菜、不要辣，謝謝。",
            viText = "Không rau mùi, không cay nhé, cảm ơn.",
        ),
        PhrasebookEntity(
            categoryKey = "dining",
            zhTwText = "半糖少冰，可以刷卡嗎？",
            viText = "Ít đá nửa đường, có quẹt thẻ được không?",
            note = "台灣手搖飲常用"
        ),
        PhrasebookEntity(
            categoryKey = "dining",
            zhTwText = "請問洗手間在哪裡？",
            viText = "Xin hỏi nhà vệ sinh ở đâu?",
        ),
        // 職場工作 / Work
        PhrasebookEntity(
            categoryKey = "work",
            zhTwText = "今天的工作已經完成了。",
            viText = "Công việc hôm nay đã hoàn thành rồi.",
        ),
        PhrasebookEntity(
            categoryKey = "work",
            zhTwText = "這個地方我不確定，可以示範一次嗎？",
            viText = "Chỗ này tôi chưa chắc chắn, bạn làm mẫu một lần được không?",
        ),
        PhrasebookEntity(
            categoryKey = "work",
            zhTwText = "請問今天需要加班嗎？",
            viText = "Xin hỏi hôm nay có cần tăng ca không?",
        ),
        PhrasebookEntity(
            categoryKey = "work",
            zhTwText = "我明天想請假一天，家裡有事。",
            viText = "Ngày mai tôi muốn xin nghỉ một ngày, nhà có việc.",
        ),
        PhrasebookEntity(
            categoryKey = "work",
            zhTwText = "請注意安全，戴好手套跟口罩。",
            viText = "Chú ý an toàn nhé, đeo găng tay và khẩu trang vào.",
        ),
        PhrasebookEntity(
            categoryKey = "work",
            zhTwText = "這個月的薪水明細麻煩幫我確認。",
            viText = "Nhờ bạn kiểm tra giúp bảng lương tháng này.",
        ),
        // 醫療緊急 / Medical & Emergency
        PhrasebookEntity(
            categoryKey = "medical",
            zhTwText = "我有點發燒跟頭痛，想看醫生。",
            viText = "Tôi hơi sốt và đau đầu, muốn đi khám bác sĩ.",
        ),
        PhrasebookEntity(
            categoryKey = "medical",
            zhTwText = "我對這個藥物過敏。",
            viText = "Tôi bị dị ứng với loại thuốc này.",
        ),
        PhrasebookEntity(
            categoryKey = "medical",
            zhTwText = "請幫我叫救護車，非常緊急！",
            viText = "Hãy giúp tôi gọi xe cấp cứu, rất khẩn cấp!",
            note = "台灣救護車 119"
        ),
        PhrasebookEntity(
            categoryKey = "medical",
            zhTwText = "附近有藥局嗎？我想買感冒藥。",
            viText = "Gần đây có hiệu thuốc không? Tôi muốn mua thuốc cảm.",
        ),
        PhrasebookEntity(
            categoryKey = "medical",
            zhTwText = "我的肚子很不舒服，從昨天開始的。",
            viText = "Bụng tôi rất khó chịu, bắt đầu từ hôm qua.",
        ),
        // 生活租屋 / Daily Life
        PhrasebookEntity(
            categoryKey = "daily",
            zhTwText = "房東你好，冷氣好像不太冷。",
            viText = "Chào chủ nhà, điều hòa hình như không lạnh lắm.",
        ),
        PhrasebookEntity(
            categoryKey = "daily",
            zhTwText = "這個月的房租跟水電費我已經轉帳了。",
            viText = "Tiền nhà và điện nước tháng này tôi đã chuyển khoản rồi.",
        ),
        PhrasebookEntity(
            categoryKey = "daily",
            zhTwText = "請問這裡的無線網路密碼是多少？",
            viText = "Xin hỏi mật khẩu wifi ở đây là gì?",
        ),
        PhrasebookEntity(
            categoryKey = "daily",
            zhTwText = "我的居留證跟護照需要辦理延長。",
            viText = "Thẻ cư trú và hộ chiếu của tôi cần làm thủ tục gia hạn.",
        ),
        PhrasebookEntity(
            categoryKey = "daily",
            zhTwText = "請問垃圾車幾點會來？",
            viText = "Xin hỏi xe rác mấy giờ sẽ tới?",
            note = "台灣日常必問"
        ),
    )
}

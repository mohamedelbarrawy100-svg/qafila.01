package com.example.model

object QafilahCopy {

    fun familiarName(fullName: String, gender: String): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val first = parts.firstOrNull() ?: "ضيف الرحمن"
        return if (gender == "female") "أم $first / $first" else "حاج $first"
    }

    fun greetingName(fullName: String, gender: String): String {
        val first = fullName.trim().split(Regex("\\s+")).firstOrNull().orEmpty().ifBlank { "ضيف الرحمن" }
        return if (gender == "female") "الحاجة $first" else "الحاج $first"
    }

    fun spacedCode(code: String): String = code.chunked(3).joinToString(" ")

    fun ageBand(age: Long): String = when {
        age >= 70 -> "فوق ٧٠"
        age >= 60 -> "٦٠ - ٦٩"
        else -> "أقل من ٦٠"
    }

    data class RitualTemplate(
        val offsetDays: Long,
        val kind: MovementKind,
        val title: String,
        val timeLabel: String,
        val place: String,
        val notes: String
    )

    val TAMATTU_PLAN = listOf(
        RitualTemplate(-1, MovementKind.MINA, "التوجه إلى منى — يوم التروية", "07:00", "مخيم منى", "الإحرام بالحج من الفندق قبل التحرك وترديد التلبية"),
        RitualTemplate(0, MovementKind.ARAFAH, "التصعيد إلى عرفة", "06:30", "مخيم عرفات", "الالتزام بمقعد الحافلة وحمل المظلة والمياه"),
        RitualTemplate(0, MovementKind.MUZDALIFAH, "الإفاضة إلى مزدلفة", "18:30", "مزدلفة", "صلاة المغرب والعشاء جمعاً وقصراً والمبيت وجمع الحصى"),
        RitualTemplate(1, MovementKind.JAMARAT, "رمي جمرة العقبة الكبرى", "07:30", "جسر الجمرات", "رمي ٧ حصيات والتكبير مع كل حصاة"),
        RitualTemplate(1, MovementKind.OTHER, "متابعة ذبح الهدي والتحلل الأول", "10:00", "مخيم منى", "انتظار تأكيد المشرف بذبح الهدي ثم الحلق أو التقصير"),
        RitualTemplate(1, MovementKind.TAWAF, "طواف الإفاضة وسعي الحج", "16:30", "المسجد الحرام", "التوجه جماعياً لأداء ركن الحج الأعظم"),
        RitualTemplate(2, MovementKind.JAMARAT, "رمي الجمرات — أول أيام التشريق", "13:30", "جسر الجمرات", "الصغرى ثم الوسطى ثم العقبة — ٧ حصيات لكل جمرة"),
        RitualTemplate(3, MovementKind.JAMARAT, "رمي الجمرات — ثاني أيام التشريق", "13:30", "جسر الجمرات", "الرمي بعد الزوال والالتزام بمسار المجموعة"),
        RitualTemplate(4, MovementKind.JAMARAT, "رمي الجمرات والنفرة من منى", "13:00", "جسر الجمرات", "الرمي للمتأخرين ثم العودة للفندق"),
        RitualTemplate(4, MovementKind.TAWAF, "طواف الوداع", "20:00", "المسجد الحرام", "آخر العهد بالبيت قبل التوجه للمطار")
    )

    data class DemoPilgrimSeed(
        val fullName: String,
        val gender: String,
        val age: Long,
        val phone: String,
        val passportNo: String,
        val address: String,
        val roomNo: String,
        val bedNo: String,
        val egyptContactName: String,
        val egyptContactPhone: String,
        val healthStatus: String,
        val conditions: String,
        val habits: String,
        val commitments: String,
        val groupIndex: Int,
        val notes: String,
        val meds: List<Triple<String, String, List<String>>>
    )

    val DEMO_PILGRIMS = listOf(
        DemoPilgrimSeed(
            fullName = "عبد الرحمن محمود سالم",
            gender = "male", age = 68, phone = "01012345601", passportNo = "A1904421",
            address = "طنطا — الغربية", roomNo = "402", bedNo = "1",
            egyptContactName = "أحمد عبد الرحمن (الابن)", egyptContactPhone = "01099887701",
            healthStatus = "chronic", conditions = "ارتفاع ضغط الدم والسكري من النوع الثاني",
            habits = "يفضل الاستيقاظ قبل الفجر بساعة", commitments = "يحتاج كرسي متحرك في المسافات الطويلة",
            groupIndex = 0, notes = "يتناول وجبة خفيفة قبل دواء السكر",
            meds = listOf(
                Triple("كونكور ٥ مجم", "قرص واحد", listOf("07:30")),
                Triple("جلوكوفاج ٥٠٠", "قرص بعد الأكل", listOf("08:30", "20:30"))
            )
        ),
        DemoPilgrimSeed(
            fullName = "فاطمة السيد حسان",
            gender = "female", age = 72, phone = "01122334402", passportNo = "A2847710",
            address = "المنصورة — الدقهلية", roomNo = "405", bedNo = "2",
            egyptContactName = "هدى مصطفى (الابنة)", egyptContactPhone = "01155667702",
            healthStatus = "needs_care", conditions = "خشونة شديدة بالركبتين وضعف في السمع",
            habits = "تسير ببطء وتحتاج مرافقة دائمة", commitments = "فحص الضغط صباحاً ومساءً",
            groupIndex = 0, notes = "مرافقة لزوجها أو إحدى السيدات في التنقلات",
            meds = listOf(
                Triple("أملوديبين ٥ مجم", "قرص صباحاً", listOf("08:00")),
                Triple("فيتامين د وكالسيوم", "قرص بعد الغداء", listOf("14:30"))
            )
        ),
        DemoPilgrimSeed(
            fullName = "محمود إبراهيم الشاذلي",
            gender = "male", age = 64, phone = "01233445503", passportNo = "A3391122",
            address = "الإسكندرية — سموحة", roomNo = "402", bedNo = "2",
            egyptContactName = "كريم محمود (الابن)", egyptContactPhone = "01277889903",
            healthStatus = "chronic", conditions = "السكري ومراقبة الكوليسترول",
            habits = "ملتزم بمواعيد المشي الصباحي", commitments = "شرب الماء بانتظام",
            groupIndex = 1, notes = "",
            meds = listOf(
                Triple("أماريل ٢ مجم", "قرص قبل الإفطار", listOf("07:15")),
                Triple("ليبيتور ٢٠ مجم", "قرص مساءً", listOf("21:30"))
            )
        ),
        DemoPilgrimSeed(
            fullName = "زينب علي عبد الفتاح",
            gender = "female", age = 58, phone = "01044556604", passportNo = "A4419083",
            address = "القاهرة — مدينة نصر", roomNo = "405", bedNo = "1",
            egyptContactName = "ياسر حسن (الزوج)", egyptContactPhone = "01022334404",
            healthStatus = "healthy", conditions = "",
            habits = "تساعد كبيرات السن في الغرفة", commitments = "",
            groupIndex = 0, notes = "منسقة غير رسمية لغرفة السيدات ٤٠٥",
            meds = emptyList()
        ),
        DemoPilgrimSeed(
            fullName = "حسين أحمد الدسوقي",
            gender = "male", age = 75, phone = "01511223305", passportNo = "A5520194",
            address = "أسيوط", roomNo = "408", bedNo = "1",
            egyptContactName = "طارق حسين (الابن)", egyptContactPhone = "01566778805",
            healthStatus = "needs_care", conditions = "قصور بالشرايين التاجية وربو خفيف",
            habits = "لا يتحمل الزحام الشديد وقت الذروة", commitments = "حمل بخاخ الربو في الجيب دائماً",
            groupIndex = 2, notes = "تجنب رمي الجمرات وقت الظهيرة الشديدة",
            meds = listOf(
                Triple("بلافيكس ٧٥", "قرص بعد الغداء", listOf("14:00")),
                Triple("بخاخ فينتولين", "بختان عند اللزوم وصباحاً", listOf("07:00", "19:00"))
            )
        ),
        DemoPilgrimSeed(
            fullName = "نادية محمد العطار",
            gender = "female", age = 61, phone = "01066778806", passportNo = "A6631205",
            address = "الزقازيق — الشرقية", roomNo = "409", bedNo = "1",
            egyptContactName = "سلمى خالد (الابنة)", egyptContactPhone = "01033445506",
            healthStatus = "chronic", conditions = "خمول الغدة الدرقية",
            habits = "", commitments = "أخذ دواء الغدة على معدة فارغة قبل الفجر",
            groupIndex = 1, notes = "",
            meds = listOf(
                Triple("إلتروكسين ٥٠ ميكرو", "قرص قبل الأكل بنصف ساعة", listOf("05:15"))
            )
        ),
        DemoPilgrimSeed(
            fullName = "إبراهيم سعيد النجار",
            gender = "male", age = 52, phone = "01177889907", passportNo = "A7742316",
            address = "بنها — القليوبية", roomNo = "408", bedNo = "2",
            egyptContactName = "منى عبد العزيز (الزوجة)", egyptContactPhone = "01199001107",
            healthStatus = "healthy", conditions = "",
            habits = "متطوع لخدمة الحاج حسين في الغرفة", commitments = "",
            groupIndex = 2, notes = "مرافق متعاون جداً",
            meds = emptyList()
        ),
        DemoPilgrimSeed(
            fullName = "سعاد حسن المهدي",
            gender = "female", age = 66, phone = "01288990008", passportNo = "A8853427",
            address = "الفيوم", roomNo = "409", bedNo = "2",
            egyptContactName = "عمر فاروق (الابن)", egyptContactPhone = "01211223308",
            healthStatus = "chronic", conditions = "ضغط مرتفع وحساسية موسمية",
            habits = "", commitments = "ارتداء الكمامة في الأماكن المزدحمة",
            groupIndex = 1, notes = "",
            meds = listOf(
                Triple("كابوتين ٢٥", "قرص صباحاً ومساءً", listOf("08:00", "20:00"))
            )
        ),
        DemoPilgrimSeed(
            fullName = "مصطفى كمال بركات",
            gender = "male", age = 63, phone = "01099001109", passportNo = "A9964538",
            address = "دمياط", roomNo = "412", bedNo = "1",
            egyptContactName = "بلال مصطفى (الابن)", egyptContactPhone = "01055443309",
            healthStatus = "healthy", conditions = "",
            habits = "", commitments = "",
            groupIndex = 3, notes = "",
            meds = emptyList()
        ),
        DemoPilgrimSeed(
            fullName = "كريمة عبد الله جاد",
            gender = "female", age = 69, phone = "01100112210", passportNo = "A1075649",
            address = "سوهاج", roomNo = "414", bedNo = "1",
            egyptContactName = "محسن جاد (الأخ)", egyptContactPhone = "01144332210",
            healthStatus = "needs_care", conditions = "تتعب من الوقوف الطويل وتحتاج رعاية مستمرة",
            habits = "تحفظ الأذكار وتحب الجلوس بالصفوف الخلفية", commitments = "قياس السكر العشوائي يومياً",
            groupIndex = 3, notes = "مقعد قريب من باب الحافلة",
            meds = listOf(
                Triple("أنسولين لانتوس", "١٦ وحدة مساءً", listOf("21:00"))
            )
        )
    )

    fun buildDoseSlots(
        workspace: SupervisorWorkspace,
        today: String = QafilahTime.todayRiyadh(),
        nowMinutes: Int = QafilahTime.nowMinutesRiyadh()
    ): List<DoseSlotItem> {
        val pilgrimMap = workspace.pilgrims.associateBy { it.id }
        val logMap = workspace.doseLogs
            .filter { it.day == today }
            .associateBy { "${it.pilgrimId}|${it.medicationId}|${it.timeLabel}" }

        val slots = mutableListOf<DoseSlotItem>()
        for (med in workspace.medications) {
            if (!med.active) continue
            val pilgrim = pilgrimMap[med.pilgrimId] ?: continue
            for (time in med.times) {
                val key = "${pilgrim.id}|${med.id}|$time"
                val log = logMap[key]
                val (state, delta) = QafilahTime.slotState(time, taken = log != null, nowMinutes = nowMinutes)
                slots.add(
                    DoseSlotItem(
                        pilgrimId = pilgrim.id,
                        pilgrimName = pilgrim.fullName,
                        pilgrimPhone = pilgrim.phone,
                        roomNo = pilgrim.roomNo,
                        medicationId = med.id,
                        medName = med.name,
                        dose = med.dose,
                        notes = med.notes,
                        timeLabel = time,
                        state = state,
                        minutesDelta = delta,
                        log = log
                    )
                )
            }
        }
        return slots
    }

    fun buildPilgrimDoseSlots(
        pilgrimId: String,
        meds: List<InboxMed>,
        todayLogs: List<DoseLog>,
        today: String = QafilahTime.todayRiyadh(),
        nowMinutes: Int = QafilahTime.nowMinutesRiyadh()
    ): List<DoseSlotItem> {
        val logMap = todayLogs
            .filter { it.day == today && it.pilgrimId == pilgrimId }
            .associateBy { "${it.medicationId}|${it.timeLabel}" }

        val orderWeight = mapOf(
            DoseSlotState.MISSED to 0,
            DoseSlotState.DUE to 1,
            DoseSlotState.UPCOMING to 2,
            DoseSlotState.TAKEN to 3
        )

        val result = mutableListOf<DoseSlotItem>()
        for (med in meds) {
            for (time in med.times) {
                val log = logMap["${med.id}|$time"]
                val (state, delta) = QafilahTime.slotState(time, taken = log != null, nowMinutes = nowMinutes)
                result.add(
                    DoseSlotItem(
                        pilgrimId = pilgrimId,
                        pilgrimName = "",
                        pilgrimPhone = "",
                        roomNo = "",
                        medicationId = med.id,
                        medName = med.name,
                        dose = med.dose,
                        notes = med.notes,
                        timeLabel = time,
                        state = state,
                        minutesDelta = delta,
                        log = log
                    )
                )
            }
        }
        return result.sortedWith(compareBy({ orderWeight[it.state] ?: 9 }, { it.timeLabel }))
    }
}

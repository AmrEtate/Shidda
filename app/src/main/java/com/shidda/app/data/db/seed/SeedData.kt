package com.shidda.app.data.db.seed

import com.shidda.app.data.db.Equipment
import com.shidda.app.data.db.MuscleGroup
import com.shidda.app.data.db.MuscleRegion
import com.shidda.app.data.db.MuscleSubgroup
import com.shidda.app.data.db.PhraseCategory
import com.shidda.app.data.db.ReminderPhrase

/**
 * Phase 1 seed data — inserted once, on first database creation.
 * The 3-level muscle tree follows the approved spec. Mapping note:
 * for Chest / Shoulders / Back / Legs / Core the middle level is the
 * region itself as one group, and the spec's named parts are subgroups.
 * For Arms the named muscles (Biceps / Triceps / Forearms) are groups,
 * each with a single "عام" subgroup, so a user can pick "باي" directly.
 * "أخرى" is the open custom branch.
 *
 * IDs are fixed (1-based, in insertion order) so the seeded tree is
 * stable across installs and backup/restore can reference it.
 */
object SeedData {

    data class RegionSeed(val region: MuscleRegion, val groups: List<GroupSeed>)
    data class GroupSeed(val group: MuscleGroup, val subgroups: List<MuscleSubgroup>)

    fun muscleTree(): List<RegionSeed> {
        var regionId = 1L
        var groupId = 1L
        var subId = 1L
        fun region(ar: String, en: String, groups: List<Pair<String, List<String>>>): RegionSeed {
            val r = MuscleRegion(id = regionId++, nameAr = ar, nameEn = en, sortOrder = (regionId - 1).toInt())
            val gs = groups.map { (groupAr, subs) ->
                val g = MuscleGroup(id = groupId++, regionId = r.id, nameAr = groupAr, sortOrder = (groupId - 1).toInt())
                val ss = subs.map { subAr ->
                    MuscleSubgroup(id = subId++, groupId = g.id, nameAr = subAr, sortOrder = (subId - 1).toInt())
                }
                GroupSeed(g, ss)
            }
            return RegionSeed(r, gs)
        }
        return listOf(
            region("الصدر", "Chest", listOf("الصدر" to listOf("الصدر العلوي", "الصدر الأوسط", "الصدر السفلي"))),
            region("الذراع", "Arms", listOf(
                "الباي" to listOf("الباي"),
                "التراي" to listOf("التراي"),
                "السواعد" to listOf("السواعد"),
            )),
            region("الكتف", "Shoulders", listOf("الكتف" to listOf("الكتف الأمامي", "الكتف الجانبي", "الكتف الخلفي"))),
            region("الظهر", "Back", listOf("الظهر" to listOf("اللاتس", "أعلى الظهر", "الترابيس", "أسفل الظهر"))),
            region("الرجل", "Legs", listOf("الرجل" to listOf("الأمامية", "الخلفية", "المؤخرة", "الداخلية", "الخارجية", "السمانة"))),
            region("الجذع", "Core", listOf("الجذع" to listOf("البطن", "الجانبية", "العضلات العميقة"))),
            region("أخرى", "Other", listOf("أخرى" to listOf("مخصص"))),
        )
    }

    fun equipment(): List<Equipment> = listOf(
        "بار" to "Barbell",
        "دامبل" to "Dumbbell",
        "كابل" to "Cable",
        "ماكينة" to "Machine",
        "سميث" to "Smith Machine",
        "أحبال مقاومة" to "Resistance Bands",
        "وزن الجسم" to "Bodyweight",
        "كيتل بيل" to "Kettlebell",
        "بنش" to "Bench",
        "بار EZ" to "EZ Bar",
    ).mapIndexed { i, (ar, en) ->
        Equipment(id = (i + 1).toLong(), nameAr = ar, nameEn = en, isBuiltin = true, sortOrder = i)
    }

    /** All 49 approved seed phrases, in the approved categories. */
    fun phrases(): List<ReminderPhrase> {
        fun p(category: PhraseCategory, text: String) =
            ReminderPhrase(category = category, textAr = text, isBuiltin = true)
        return listOf(
            // 1 — Islamic reminders (14)
            p(PhraseCategory.ISLAMIC, "اللهم صلِّ وسلم وبارك على نبينا محمد، وعلى آله وصحبه أجمعين."),
            p(PhraseCategory.ISLAMIC, "سبحان الله وبحمده، سبحان الله العظيم."),
            p(PhraseCategory.ISLAMIC, "لا حول ولا قوة إلا بالله العلي العظيم — كنزٌ من كنوز الجنة ومصدر كل قوة."),
            p(PhraseCategory.ISLAMIC, "أستغفر الله العظيم وأتوب إليه."),
            p(PhraseCategory.ISLAMIC, "حسبي الله لا إله إلا هو عليه توكلت وهو رب العرش العظيم."),
            p(PhraseCategory.ISLAMIC, "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير."),
            p(PhraseCategory.ISLAMIC, "اللهم إني أسألك العافية في بدني، والبركة في وقتي وجهدي."),
            p(PhraseCategory.ISLAMIC, "سبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر."),
            p(PhraseCategory.ISLAMIC, "\"المؤمن القوي خير وأحب إلى الله من المؤمن الضعيف، وفي كلٍّ خير\" — اجعل نيتك القوة في طاعة الله."),
            p(PhraseCategory.ISLAMIC, "جدّد نيتك قبل التمرين؛ فجسدك أمانة، والعناية به شكرٌ لله على نعمته."),
            p(PhraseCategory.ISLAMIC, "\"وأن ليس للإنسان إلا ما سعى * وأن سعيه سوف يُرى\" — ابذل جهدك وتوكل على الله."),
            p(PhraseCategory.ISLAMIC, "ابدأ بـ \"بسم الله\"، واستعن بالله في كل عدةٍ وثقل."),
            p(PhraseCategory.ISLAMIC, "الحمد لله الذي عافانا في أجسادنا وأقدرنا على الحركة والتمرين."),
            p(PhraseCategory.ISLAMIC, "تذكّر أذكار الصباح والمساء لتحفظك وتبارك في يومك."),
            // 2 — Workout / commitment reminders (12)
            p(PhraseCategory.MOTIVATIONAL, "الشدّة تصنع القوة.. حان وقت التمرين!"),
            p(PhraseCategory.MOTIVATIONAL, "الألم الذي تشعر به اليوم، هو القوة التي ستشعر بها غدًا."),
            p(PhraseCategory.MOTIVATIONAL, "لا تنتظر الحماس ليأتيك؛ ابدأ التمرين وسيأتي الحماس مع أول مجموعة."),
            p(PhraseCategory.MOTIVATIONAL, "الالتزام في الأيام التي لا تملك فيها رغبة هو ما يميز الأبطال."),
            p(PhraseCategory.MOTIVATIONAL, "ساعة واحدة في الجيم تساوي 4% فقط من يومك.. لا أعذار اليوم!"),
            p(PhraseCategory.MOTIVATIONAL, "عضلاتك لا تعرف الأعذار، بل تعرف الجهد والاستمرارية."),
            p(PhraseCategory.MOTIVATIONAL, "كل تمرين تلتزم به اليوم هو استثمار في صحتك وقوتك لسنوات قادمة."),
            p(PhraseCategory.MOTIVATIONAL, "لا تقارن بدايتك بموسم حصاد غيرك؛ ركّز على كسر رقمك أنت فقط."),
            p(PhraseCategory.MOTIVATIONAL, "الانضباط هو أن تفعل ما يجب فعله حتى عندما لا تريد ذلك."),
            p(PhraseCategory.MOTIVATIONAL, "الحديد لا يكذب؛ ما تزرعه من جهد ستحصده نتائج."),
            p(PhraseCategory.MOTIVATIONAL, "أصعب خطوة هي الوصول لباب الجيم.. الباقي متعة وتحدٍّ."),
            p(PhraseCategory.MOTIVATIONAL, "غدًا ستشكر نفسك لأنك لم تستسلم اليوم."),
            // 3 — In-workout / PR phrases (8)
            p(PhraseCategory.PR, "رقم قياسي جديد! وحش، استمر في كسر حدودك 🔥"),
            p(PhraseCategory.PR, "تطور مذهل! هذا الوزن كان حلمًا بالأمس، واليوم أصبح إحماءً."),
            p(PhraseCategory.PR, "شدّة أعلى، مستوى جديد.. مبروك الرقم القياسي!"),
            p(PhraseCategory.PR, "العدّات الأخيرة الصعبة هي التي تصنع الفارق الحقيقي.. لا تتوقف!"),
            p(PhraseCategory.PR, "تركيزك عالٍ اليوم! حافظ على الأداء الصحيح وتنفس بانتظام."),
            p(PhraseCategory.PR, "أنت أقوى مما تتخيل.. مجموعة واحدة إضافية تفصلك عن القمة."),
            p(PhraseCategory.PR, "زيادة تدريجية ممتازة! هكذا تُبنى القوة الحقيقية خطوة بخطوة."),
            p(PhraseCategory.PR, "لا تسرق من نفسك العدّات؛ أتمم المدى الحركي الكامل بكل ثبات."),
            // 4 — Session completion / comeback (8)
            p(PhraseCategory.SESSION_END, "أنهيت الجلسة بنجاح! الحمد لله على التمام، وكل مجموعة اليوم هي خطوة للأمام."),
            p(PhraseCategory.SESSION_END, "مجهود جبار اليوم! اهتم بالماء، البروتين، والنوم الجيد لتعود أقوى."),
            p(PhraseCategory.SESSION_END, "تمت المهمة بنجاح ✓ يوم آخر من الالتزام يضاف إلى سجلك."),
            p(PhraseCategory.SESSION_END, "العضلات تُبنى في وقت الراحة والاستشفاء.. أحسنت صنعًا اليوم."),
            p(PhraseCategory.COMEBACK, "اشتقنا لحضورك في الجيم! ارجع ولو بتمرينة خفيفة واستعد إيقاعك."),
            p(PhraseCategory.COMEBACK, "التوقف المؤقت لا يعني الفشل؛ العبرة بمن يعود ويكمل الطريق."),
            p(PhraseCategory.COMEBACK, "الاستمرارية أهم من المثالية.. ابدأ من جديد اليوم ولو بنصف طاقتك."),
            p(PhraseCategory.COMEBACK, "لا تدع انقطاع أيام قليلة يهدم ما بنيته في شهور.. عد اليوم!"),
            // 5 — Inspiring quotes (7)
            p(PhraseCategory.QUOTE, "\"القوة لا تأتي من القدرة الجسدية، بل تأتي من إرادة لا تُقهر.\""),
            p(PhraseCategory.QUOTE, "\"نحن ما نفعله بشكل متكرر؛ لذا فإن التميز ليس فعلاً، بل هو عادة.\" — أرسطو"),
            p(PhraseCategory.QUOTE, "\"لا يُقاس النجاح بالموقع الذي وصلت إليه، بل بالعقبات التي تغلبت عليها.\""),
            p(PhraseCategory.QUOTE, "\"قطرات الماء المتواصلة تثقب الصخر، لا بالعنف، بل بالتكرار.\""),
            p(PhraseCategory.QUOTE, "\"اهتم بجسدك، فهو المكان الوحيد الذي ستعيش فيه طوال حياتك.\""),
            p(PhraseCategory.QUOTE, "\"الصبر والمثابرة لهما تأثير سحري تختفي أمامه الصعوبات وتتلاشى العوائق.\""),
            p(PhraseCategory.QUOTE, "\"الفرق بين المستحيل والممكن يكمن في عزيمة الإنسان وإصراره.\""),
        )
    }
}

package com.example.domain

import com.example.i18n.AppLanguage

enum class MasteryState(val wireValue: String) {
    NOT_ASSESSED("not_assessed"),
    NEEDS_PRACTICE("needs_practice"),
    IMPROVING("improving"),
    DEMONSTRATED("demonstrated"),
    MASTERED("mastered");

    companion object {
        fun fromWire(value: String?): MasteryState =
            entries.firstOrNull { it.wireValue == value } ?: NOT_ASSESSED
    }
}

data class SkillNodeDefinition(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val subject: String,
    val prerequisites: List<String>,
    val unlocks: List<String>,
    val summaryEn: String,
    val summaryAr: String,
) {
    fun title(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) titleAr else titleEn
    fun summary(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) summaryAr else summaryEn
}

data class SubjectOption(
    val id: String,
    val labelEn: String,
    val labelAr: String,
) {
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) labelAr else labelEn
}

object KnowledgeTaxonomy {
    val subjects: List<SubjectOption> = listOf(
        SubjectOption("Auto-detect", "Auto-detect", "تحديد تلقائي"),
        SubjectOption("Mathematics", "Mathematics", "الرياضيات"),
        SubjectOption("Algebra", "Algebra", "الجبر"),
        SubjectOption("Geometry", "Geometry", "الهندسة"),
        SubjectOption("Physics", "Physics", "الفيزياء"),
        SubjectOption("Chemistry", "Chemistry", "الكيمياء"),
        SubjectOption("Biology", "Biology", "الأحياء"),
        SubjectOption("English", "English", "اللغة الإنجليزية"),
        SubjectOption("Arabic", "Arabic", "اللغة العربية"),
        SubjectOption("Programming", "Programming", "البرمجة"),
        SubjectOption("Logical Reasoning", "Logic & Reasoning", "التفكير المنطقي"),
        SubjectOption("Other", "Other", "أخرى"),
    )

    val skillGraph: List<SkillNodeDefinition> = listOf(
        SkillNodeDefinition(
            id = "integer_arithmetic",
            titleEn = "Signed Integer Operations",
            titleAr = "العمليات على الأعداد الصحيحة والإشارات",
            subject = "Mathematics",
            prerequisites = emptyList(),
            unlocks = listOf("order_of_operations", "negative_sign_distribution"),
            summaryEn = "Adding, subtracting, multiplying, and dividing positive and negative numbers accurately.",
            summaryAr = "جمع وطرح وضرب وقسمة الأعداد الموجبة والسالبة بدقة.",
        ),
        SkillNodeDefinition(
            id = "order_of_operations",
            titleEn = "Order of Operations",
            titleAr = "ترتيب العمليات الحسابية",
            subject = "Mathematics",
            prerequisites = listOf("integer_arithmetic"),
            unlocks = listOf("distributive_property", "exponent_rules"),
            summaryEn = "Evaluating parentheses, exponents, multiplication/division, and addition/subtraction in valid sequence.",
            summaryAr = "تنفيذ الأقواس والأسس والضرب والقسمة والجمع والطرح بالترتيب الصحيح.",
        ),
        SkillNodeDefinition(
            id = "fraction_operations",
            titleEn = "Fraction Equivalence & Operations",
            titleAr = "الكسور المتكافئة والعمليات عليها",
            subject = "Mathematics",
            prerequisites = listOf("integer_arithmetic"),
            unlocks = listOf("ratios_proportions", "linear_equation_balancing"),
            summaryEn = "Finding common denominators, simplifying, and operating across numerators and denominators.",
            summaryAr = "توحيد المقامات وتبسيط الكسور وإجراء العمليات الحسابية عليها.",
        ),
        SkillNodeDefinition(
            id = "ratios_proportions",
            titleEn = "Ratios & Proportional Reasoning",
            titleAr = "النسب والتناسب",
            subject = "Mathematics",
            prerequisites = listOf("fraction_operations"),
            unlocks = listOf("unit_conversion", "linear_equation_balancing"),
            summaryEn = "Maintaining multiplicative relationships when scaling quantities or solving proportions.",
            summaryAr = "الحفاظ على العلاقة الضربية عند مقارنة الكميات وحل التناسبات.",
        ),
        SkillNodeDefinition(
            id = "negative_sign_distribution",
            titleEn = "Negative Sign Distribution",
            titleAr = "توزيع الإشارة السالبة",
            subject = "Algebra",
            prerequisites = listOf("integer_arithmetic"),
            unlocks = listOf("distributive_property", "linear_equation_balancing"),
            summaryEn = "Distributing a negative factor or minus sign across every term inside parentheses.",
            summaryAr = "توزيع العامل السالب أو إشارة الطرح على جميع حدود ما داخل القوس.",
        ),
        SkillNodeDefinition(
            id = "distributive_property",
            titleEn = "Distributive Property & Like Terms",
            titleAr = "خاصية التوزيع وجمع الحدود المتشابهة",
            subject = "Algebra",
            prerequisites = listOf("order_of_operations", "negative_sign_distribution"),
            unlocks = listOf("linear_equation_balancing", "quadratic_factoring"),
            summaryEn = "Multiplying outside factors across every grouped term and combining matching variables.",
            summaryAr = "ضرب العامل الخارجي في كل حد داخل القوس ثم جمع الحدود المتشابهة.",
        ),
        SkillNodeDefinition(
            id = "exponent_rules",
            titleEn = "Exponent Laws & Powers",
            titleAr = "قوانين الأسس والقوى",
            subject = "Algebra",
            prerequisites = listOf("order_of_operations"),
            unlocks = listOf("quadratic_factoring", "scientific_formulas"),
            summaryEn = "Combining, multiplying, and raising powers without adding or multiplying bases incorrectly.",
            summaryAr = "تطبيق قوانين ضرب وقسمة ورفع القوى دون الخلط بين الأساس والأس.",
        ),
        SkillNodeDefinition(
            id = "linear_equation_balancing",
            titleEn = "Equation Balancing & Inverse Ops",
            titleAr = "توازن المعادلات والعمليات العكسية",
            subject = "Algebra",
            prerequisites = listOf("distributive_property", "fraction_operations"),
            unlocks = listOf("quadratic_factoring", "scientific_formulas", "geometry_properties"),
            summaryEn = "Applying identical inverse operations to both sides of an equation to isolate variables.",
            summaryAr = "تطبيق العملية العكسية نفسها على طرفي المعادلة لعزل المتغير.",
        ),
        SkillNodeDefinition(
            id = "quadratic_factoring",
            titleEn = "Quadratic Expansion & Factoring",
            titleAr = "فك وتحليل العبارات التربيعية",
            subject = "Algebra",
            prerequisites = listOf("distributive_property", "exponent_rules", "linear_equation_balancing"),
            unlocks = emptyList(),
            summaryEn = "Expanding binomials carefully and factoring quadratics using verified product-sum pairs.",
            summaryAr = "فك الأقواس الثنائية وتحليل المعادلات التربيعية بدقة.",
        ),
        SkillNodeDefinition(
            id = "geometry_properties",
            titleEn = "Geometric Theorems & Angle/Area Laws",
            titleAr = "النظريات الهندسية والزوايا والمساحات",
            subject = "Geometry",
            prerequisites = listOf("linear_equation_balancing"),
            unlocks = emptyList(),
            summaryEn = "Connecting triangle, polygon, circle, and Pythagorean properties to given measurements.",
            summaryAr = "ربط خصائص المثلثات والمضلعات والدوائر ونظرية فيثاغورس بالمعطيات الهندسية.",
        ),
        SkillNodeDefinition(
            id = "unit_conversion",
            titleEn = "Unit Conversion & Dimensional Checks",
            titleAr = "تحويل الوحدات والتحقق البعدي",
            subject = "Physics",
            prerequisites = listOf("ratios_proportions"),
            unlocks = listOf("scientific_formulas"),
            summaryEn = "Aligning SI units and conversion factors before substituting values into physical formulas.",
            summaryAr = "توحيد وحدات القياس ومعاملات التحويل قبل التعويض في القوانين العلمية.",
        ),
        SkillNodeDefinition(
            id = "scientific_formulas",
            titleEn = "Scientific Formula Substitution",
            titleAr = "التعويض وإعادة ترتيب القوانين العلمية",
            subject = "Physics",
            prerequisites = listOf("unit_conversion", "linear_equation_balancing"),
            unlocks = listOf("biology_systems"),
            summaryEn = "Rearranging physics or chemistry equations symbolically before plugging in measured values.",
            summaryAr = "إعادة ترتيب القانون العلمي رمزياً قبل التعويض بالقيم المقاسة.",
        ),
        SkillNodeDefinition(
            id = "biology_systems",
            titleEn = "Biological Processes & Cause-Effect",
            titleAr = "العمليات الحيوية والعلاقات السببية",
            subject = "Biology",
            prerequisites = listOf("scientific_formulas"),
            unlocks = emptyList(),
            summaryEn = "Tracing cellular, genetic, and physiological mechanisms from cause to observable outcome.",
            summaryAr = "تتبع العمليات الخلوية والوراثية والحيوية من السبب إلى النتيجة الملاحظة.",
        ),
        SkillNodeDefinition(
            id = "programming_logic",
            titleEn = "Algorithmic & Control-Flow Reasoning",
            titleAr = "التفكير الخوارزمي وتتبع الكود",
            subject = "Programming",
            prerequisites = listOf("general_reasoning"),
            unlocks = emptyList(),
            summaryEn = "Tracing variables, conditionals, loops, and edge cases step by step before coding.",
            summaryAr = "تتبع المتغيرات والشروط والحلقات والحالات الحدية خطوة بخطوة.",
        ),
        SkillNodeDefinition(
            id = "grammar_syntax",
            titleEn = "Sentence Structure & Agreement",
            titleAr = "بنية الجملة والتوافق النحوي",
            subject = "Arabic",
            prerequisites = emptyList(),
            unlocks = listOf("general_reasoning"),
            summaryEn = "Verifying subject-verb agreement, tense consistency, and syntactic dependencies.",
            summaryAr = "التحقق من الإعراب والتوافق النحوي وزمن الفعل وبنية الجملة.",
        ),
        SkillNodeDefinition(
            id = "general_reasoning",
            titleEn = "Step-by-Step Logical Verification",
            titleAr = "التحقق المنطقي المتسلسل",
            subject = "Logical Reasoning",
            prerequisites = emptyList(),
            unlocks = listOf("programming_logic"),
            summaryEn = "Checking each inference step against explicit premises without skipping hidden assumptions.",
            summaryAr = "مراجعة كل خطوة استنتاجية مقابل المعطيات الصريحة دون القفز على المقدمات.",
        ),
    )

    fun findNode(skillId: String?): SkillNodeDefinition =
        skillGraph.firstOrNull { it.id == skillId }
            ?: skillGraph.last()
}

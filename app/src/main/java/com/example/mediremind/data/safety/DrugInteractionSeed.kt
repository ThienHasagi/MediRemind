package com.example.mediremind.data.safety

/** Finite starter dataset. Severity is the app's conservative triage, not an FDA severity rating.
 * Each source supports the effect; a clinician must validate this dataset before clinical release.
 * MINOR is supported by the schema/checker, but no unverified minor pairs are invented here.
 */
object DrugInteractionSeed {
    const val VERSION = "2026-12-16.1"
    fun rules(): List<DrugInteractionEntity> = buildList {
        fun rule(a: String, b: String, severity: InteractionSeverity, effect: String, advice: String, url: String) {
            val pair = listOf(InnNames.canonical(a), InnNames.canonical(b)).sorted()
            add(DrugInteractionEntity(pair[0], pair[1], severity.name, effect, advice, url, VERSION))
        }
        val warfarin = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=72d3ea20-27e4-4368-a666-a9b76530dbb9"
        listOf("ibuprofen", "naproxen", "diclofenac", "acetylsalicylic acid", "clopidogrel").forEach {
            rule("warfarin", it, InteractionSeverity.MAJOR, "Tăng nguy cơ xuất huyết, có thể nghiêm trọng.",
                "Tránh tự phối hợp; hỏi bác sĩ/dược sĩ về nguy cơ chảy máu và theo dõi INR.", warfarin)
        }
        listOf("amiodarone", "metronidazole", "fluconazole", "sulfamethoxazole").forEach {
            rule("warfarin", it, InteractionSeverity.MAJOR, "Có thể tăng tác dụng chống đông của warfarin và gây xuất huyết.",
                "Chỉ phối hợp theo hướng dẫn của bác sĩ và theo dõi INR.", warfarin)
        }
        rule("warfarin", "miconazole", InteractionSeverity.MAJOR,
            "Miconazole có thể làm tăng tác dụng của warfarin. Đã ghi nhận xuất huyết nghiêm trọng, đặc biệt với gel dùng trong miệng.",
            "Đối chiếu dạng dùng trên bao bì và hỏi bác sĩ hoặc dược sĩ trước khi phối hợp. Gel dùng trong miệng bán không cần đơn chống chỉ định với warfarin.",
            "https://www.gov.uk/drug-safety-update/topical-miconazole-including-oral-gel-reminder-of-potential-for-serious-interactions-with-warfarin")
        rule("warfarin", "paracetamol", InteractionSeverity.MODERATE,
            "Dùng paracetamol đều đặn kéo dài có thể tăng tác dụng chống đông và nguy cơ chảy máu.",
            "Trao đổi với bác sĩ nếu cần dùng paracetamol thường xuyên.",
            "https://www.medicines.org.uk/emc/product/6474/smpc")
        rule("warfarin", "amoxicillin", InteractionSeverity.MODERATE,
            "Đã ghi nhận tăng INR khi phối hợp amoxicillin với thuốc chống đông uống.",
            "Hỏi bác sĩ về theo dõi INR trong thời gian phối hợp.",
            "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=04a31a42-d79e-bbb4-e063-6394a90a63ee")
        val apixaban = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=19a60552-374d-4b8b-a8ce-ceae252ea5ba"
        listOf("acetylsalicylic acid", "ibuprofen", "naproxen", "diclofenac", "clopidogrel", "warfarin", "enoxaparin").forEach {
            rule("apixaban", it, InteractionSeverity.MAJOR, "Tăng nguy cơ chảy máu khi phối hợp thuốc chống đông.",
                "Chỉ phối hợp theo chỉ định và giám sát của bác sĩ; không tự ngừng thuốc chống đông.", apixaban)
        }
        val rivaroxaban = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=10db92f9-2300-4a80-836b-673e1ae91610"
        listOf("acetylsalicylic acid", "ibuprofen", "naproxen", "diclofenac", "clopidogrel", "warfarin", "apixaban", "enoxaparin").forEach {
            rule("rivaroxaban", it, InteractionSeverity.MAJOR, "Có thể tăng nguy cơ xuất huyết nghiêm trọng.",
                "Hỏi bác sĩ về việc phối hợp. Không tự ngừng thuốc chống đông.", rivaroxaban)
        }
        mapOf("apixaban" to apixaban, "rivaroxaban" to rivaroxaban).forEach { (anticoagulant, source) ->
            listOf("carbamazepine", "phenytoin", "rifampin").forEach {
                rule(anticoagulant, it, InteractionSeverity.MAJOR, "Có thể giảm tác dụng chống đông và tăng nguy cơ huyết khối.",
                    "Nhãn thuốc khuyến cáo tránh phối hợp. Trao đổi với bác sĩ để xem lại đơn.", source)
            }
        }
        val simvastatin = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=5c760852-800b-463e-8059-06a9a82c2225"
        listOf("clarithromycin", "erythromycin", "itraconazole", "ketoconazole", "gemfibrozil").forEach {
            rule("simvastatin", it, InteractionSeverity.MAJOR, "Tăng nguy cơ bệnh cơ, tiêu cơ vân và tổn thương thận.",
                "Phối hợp bị chống chỉ định theo nhãn simvastatin; liên hệ bác sĩ/dược sĩ để xem lại đơn.", simvastatin)
        }
        rule("simvastatin", "amlodipine", InteractionSeverity.MODERATE, "Tăng nguy cơ độc tính trên cơ của simvastatin.",
            "Bác sĩ cần kiểm tra liều: nhãn giới hạn simvastatin tối đa 20 mg/ngày khi phối hợp. Không tự chỉnh liều.", simvastatin)
        val potassium = "https://dailymed.nlm.nih.gov/dailymed/getFile.cfm?setid=f988aa11-60ed-411e-e053-6294a90a522a&type=pdf"
        listOf("enalapril", "lisinopril", "captopril", "losartan", "valsartan", "potassium chloride", "trimethoprim").forEach {
            rule("spironolactone", it, InteractionSeverity.MAJOR, "Có thể tăng kali máu nghiêm trọng.",
                "Không tự phối hợp; bác sĩ cần đánh giá chức năng thận và theo dõi kali máu.", potassium)
        }
        rule("spironolactone", "lithium", InteractionSeverity.MAJOR, "Có thể tăng nồng độ lithium và nguy cơ ngộ độc.",
            "Cần bác sĩ đánh giá và theo dõi nồng độ lithium khi phối hợp.", potassium)
        val renal = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=42f49299-7ae5-4d30-86eb-66b739c0e95d"
        listOf("lisinopril", "enalapril", "captopril").forEach { ace ->
            listOf("ibuprofen", "naproxen", "diclofenac").forEach { nsaid ->
                rule(ace, nsaid, InteractionSeverity.MODERATE, "Tăng nguy cơ suy thận và giảm hiệu quả hạ huyết áp, nhất là ở người cao tuổi.",
                    "Hỏi bác sĩ/dược sĩ; cần theo dõi chức năng thận và huyết áp. Uống cách giờ không loại bỏ nguy cơ.", renal)
            }
        }
        val clopidogrel = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=25ed3120-7960-4e87-8422-de5c2026062c"
        listOf("omeprazole", "esomeprazole").forEach {
            rule("clopidogrel", it, InteractionSeverity.MAJOR, "Giảm tác dụng chống kết tập tiểu cầu của clopidogrel.",
                "Tránh phối hợp theo nhãn thuốc; hỏi bác sĩ về lựa chọn thay thế. Cách giờ không khắc phục tương tác này.", clopidogrel)
        }
        val diclofenac = "https://dailymed.nlm.nih.gov/dailymed/fda/fdaDrugXsl.cfm?setid=e947653c-6789-4c15-82c9-4b1402f6d6ac&type=display"
        listOf("ibuprofen", "naproxen", "meloxicam", "celecoxib", "acetylsalicylic acid").forEach {
            rule("diclofenac", it, InteractionSeverity.MAJOR, "Có thể tăng độc tính tiêu hóa, bao gồm nguy cơ loét và xuất huyết.",
                "Trao đổi với bác sĩ để kiểm tra chỉ định trước khi phối hợp.", diclofenac)
        }
        val methotrexate = "https://medsafe.govt.nz/profs/PUArticles/PDF/Prescriber-Update-Vol-43-No-1-March-2022.pdf#page=6"
        listOf("trimethoprim", "sulfamethoxazole").forEach {
            rule("methotrexate", it, InteractionSeverity.MAJOR, "Có thể ức chế tủy xương nghiêm trọng, làm giảm các tế bào máu.",
                "Tránh tự phối hợp. Bác sĩ cần xem lại đơn thuốc.", methotrexate)
        }
        val sildenafil = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=c5ac2265-393a-4fbe-b974-1dd0b9243ec8"
        listOf("nitroglycerin", "isosorbide mononitrate", "isosorbide dinitrate", "riociguat").forEach {
            rule("sildenafil", it, InteractionSeverity.MAJOR, "Có thể gây tụt huyết áp nghiêm trọng.",
                "Phối hợp bị chống chỉ định theo nhãn sildenafil. Liên hệ bác sĩ để xem lại đơn.", sildenafil)
        }
        val thyroid = "https://www.dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=8cca8232-8e37-f4fa-e053-2a95a90aac3a"
        listOf("calcium carbonate", "ferrous sulfate").forEach {
            rule("levothyroxine", it, InteractionSeverity.MODERATE, "Giảm hấp thu levothyroxine, có thể làm giảm hiệu quả điều trị.",
                "Theo nhãn levothyroxine, dùng cách ít nhất 4 giờ. Đối chiếu lịch cụ thể với bác sĩ/dược sĩ.", thyroid)
        }
        val qt = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=352ed423-fc16-47bb-8e25-98e1c20f9991"
        listOf("clarithromycin", "erythromycin").forEach {
            rule("amiodarone", it, InteractionSeverity.MAJOR, "Tăng nguy cơ kéo dài QT và loạn nhịp xoắn đỉnh.",
                "Tránh tự phối hợp; liên hệ bác sĩ/dược sĩ để xem lại đơn.", qt)
        }
        rule("amiodarone", "digoxin", InteractionSeverity.MAJOR, "Có thể tăng nồng độ digoxin và gây ngộ độc.",
            "Bác sĩ cần đánh giá liều và theo dõi digoxin; không tự thay đổi liều.", qt)
        val serotonin = "https://www.accessdata.fda.gov/drugsatfda_docs/label/2026/215133s004lbl.pdf"
        rule("sertraline", "tramadol", InteractionSeverity.MAJOR, "Tăng nguy cơ hội chứng serotonin, có thể đe dọa tính mạng.",
            "Tránh tự phối hợp; bác sĩ cần đánh giá và giám sát nếu có chỉ định.", serotonin)
        rule("sertraline", "linezolid", InteractionSeverity.MAJOR,
            "Phối hợp linezolid với sertraline có thể gây hội chứng serotonin nghiêm trọng.",
            "Bác sĩ cần đánh giá lựa chọn điều trị và theo dõi nếu phải dùng linezolid. Không tự ngừng hoặc đổi liều sertraline.",
            "https://www.accessdata.fda.gov/drugsatfda_docs/label/2024/206473s010lbl.pdf#page=6")
        val sedation = "https://www.fda.gov/drugs/information-drug-class/new-safety-measures-announced-opioid-analgesics-prescription-opioid-cough-products-and"
        listOf("tramadol", "codeine", "morphine").forEach { opioid ->
            listOf("diazepam", "alprazolam").forEach {
                rule(opioid, it, InteractionSeverity.MAJOR, "Có thể gây an thần sâu và ức chế hô hấp.",
                    "Tránh tự phối hợp; chỉ dùng khi bác sĩ chỉ định và theo dõi.", sedation)
            }
        }
        rule("amoxicillin", "allopurinol", InteractionSeverity.MODERATE, "Tăng nguy cơ phát ban.",
            "Báo bác sĩ/dược sĩ nếu xuất hiện phát ban; không tự đổi thuốc.",
            "https://www.dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=2700df91-c5ef-4931-9ad7-a3c1c146ccac")
        rule("betahistine", "selegiline", InteractionSeverity.MODERATE,
            "Dữ liệu trong phòng thí nghiệm cho thấy selegiline có thể làm chậm chuyển hóa betahistine.",
            "Hỏi bác sĩ hoặc dược sĩ để đối chiếu trước khi dùng chung.",
            "https://www.medicines.org.uk/emc/product/7053/smpc")
    }.distinctBy { it.ingredientA to it.ingredientB }
}

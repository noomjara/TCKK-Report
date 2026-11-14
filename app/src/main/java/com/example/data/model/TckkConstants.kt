package com.example.data.model

object TckkConstants {
    val OPERATORS = listOf(
        "Vattana",
        "Jatvrit",
        "Preecha",
        "Chaiya",
        "Nattapon",
        "Jara",
        "Yuttasak",
        "อื่นๆ"
    )

    val STATUS_LIST = listOf(
        "ซ่อมเสร็จสมบูรณ์",
        "ซ่อมชั่วคราว",
        "รออะไหล่",
        "รอดำเนินการ",
        "อื่นๆ"
    )

    val JOB_TYPES = listOf("CM", "PM", "EM", "IM")

    val JOB_TYPE_LABELS = mapOf(
        "CM" to "CM (ซ่อมตามอาการ)",
        "PM" to "PM (ซ่อมบำรุงตามแผน)",
        "EM" to "EM (ซ่อมฉุกเฉิน)",
        "IM" to "IM (ปรับปรุงเครื่องจักร)"
    )

    val MACHINE_UNITS: Map<String, List<String>> = mapOf(
        "4FG115" to listOf(
            "INFEED", "SHUTTER CAR", "PREFEEDER", "FEED",
            "PRINTER # 1", "PRINTER # 2", "PRINTER # 3", "PRINTER # 4",
            "SLOT", "FOLDER GLUER", "COUNTER", "TYING", "LOADFORMER", "OUTFEED", "อื่นๆ"
        ),
        "2FGR96" to listOf(
            "INFEED", "SHUTTER CAR", "PREFEEDER", "FEED",
            "PRINTER # 1", "PRINTER # 2", "SLOT", "ROTARY",
            "FOLDER GLUER", "COUNTER", "TYING", "LOADFORMER", "OUTFEED", "อื่นๆ"
        ),
        "3FGR100" to listOf(
            "INFEED", "SHUTTER CAR", "PREFEEDER", "FEED",
            "PRINTER # 1", "PRINTER # 2", "PRINTER # 3", "SLOT",
            "FOLDER GLUER", "COUNTER", "TYING", "ROBOT", "OUTFEED", "อื่นๆ"
        ),
        "3FM115" to listOf(
            "INFEED", "SHUTTER CAR", "PREFEEDER", "FEED",
            "PRINTER # 1", "PRINTER # 2", "PRINTER # 3", "SLOT",
            "STACKER", "OUTFEED", "อื่นๆ"
        ),
        "PLATEN DIE CUT" to listOf(
            "FEED", "PREFEEDER", "DELIVERY", "BREAKER", "PRESS", "STRIPPING", "อื่นๆ"
        ),
        "CORRU" to listOf(
            "SINGLE FACER B/F", "PAPER GUIDE C/F", "PAPER GUIDE B/F", "CUTTER BLOWER", "SINGLE FACER C/F",
            "CUTOFF", "DOUBLE FACER", "DOLLY CAR 1", "DOLLY CAR 2", "DOLLY CAR 3", "DOLLY CAR 4", "DOLLY CAR 5",
            "DOLLY CAR 6", "DOLLY CAR 7", "DOLLY CAR 8", "DOLLY CAR 9", "DOLLY CAR 10", "E-L FOR SINGLE",
            "E-L FOR GM", "GLUE MACHINE", "MILL ROLL STAND 1", "MILL ROLL STAND 2", "MILL ROLL STAND 3",
            "MILL ROLL STAND 4", "MILL ROLL STAND 5", "OUT FEED", "ROTARY SHEAR", "SUCTION BLOWER",
            "SPLICER 1", "SPLICER 2", "SPLICER 3", "SPLICER 4", "SPLICER 5", "SLITTER SCORER 1",
            "SLITTER SCORER 2", "STACKER", "TRIM MASTER", "อื่นๆ"
        ),
        "TRANSFER CAR" to listOf(
            "TRANSFER CAR ลูกฟูก", "TRANSFER CAR พิมพ์", "อื่นๆ"
        ),
        "อื่นๆ" to listOf("อื่นๆ")
    )
}

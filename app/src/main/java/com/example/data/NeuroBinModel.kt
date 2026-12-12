package com.example.data

data class TaxonomicDomain(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val keyComponents: List<String>,
    val primaryFunction: String
)

data class TelemetryData(
    val nodeId: String = "MX-SQ-3000_G6",
    val version: String = "v28.4-DIRECT",
    val operator: String = "José Francisco Cantoriano Leyva",
    val rfc: String = "CALF8712186T5",
    val orcid: String = "0009-0007-6963-1205",
    val entropy: Double = 0.998,
    val entropyFormulaValue: Double = 3.14159,
    val clockHz: String = "97.50 GHz",
    val encryption: String = "ML-KEM-1024_Σ",
    val wsStatus: String = "CONNECTED",
    val wsEndpoint: String = "wss://api.neurospark.inc/ws/kumi-stream",
    val gcpProject: String = "cantoriano-leyvajf",
    val gcsBucket: String = "gs://kumi-ghost-alef-g6-000155",
    val terminalDevice: String = "OPPO CPH2669 (Android 14 TPM 2.0)"
)

object NeuroBinRepository {
    val domains = listOf(
        TaxonomicDomain(
            id = "pharma",
            title = "01. Farmacéutico",
            subtitle = "Neurobin-MNT Formulation",
            description = "Medical formulation combining Methylcobalamin, Pregabalin, and Nortriptyline for diabetic neuropathy and neuropathic pain management.",
            keyComponents = listOf("Methylcobalamin (B12)", "Pregabalin", "Nortriptyline"),
            primaryFunction = "Peripheral nerve regeneration and neuropathic pain modulation."
        ),
        TaxonomicDomain(
            id = "molecular",
            title = "02. Biología Molecular",
            subtitle = "Protease TMPRSS11c",
            description = "Transmembrane protease serine 11c comprising 431 amino acids with SEA domain, involved in epithelial barrier and mucosal dynamics.",
            keyComponents = listOf("431 Amino Acids", "SEA Domain", "Serine Protease catalytic triad"),
            primaryFunction = "Extracellular cleavage and signaling modulation."
        ),
        TaxonomicDomain(
            id = "vision",
            title = "03. Visión por Computadora",
            subtitle = "NeuroBin Waste AI",
            description = "Edge convolutional neural network (CNN) pipeline deployed on Raspberry Pi and mobile accelerators for automated waste segregation.",
            keyComponents = listOf("CNN Architecture", "Edge Tensor Acceleration", "Real-time Classifiers"),
            primaryFunction = "Automated object detection and ecological waste sorting."
        ),
        TaxonomicDomain(
            id = "computation",
            title = "04. Entorno Auditado",
            subtitle = "ALEPH-Σ v28.4-DIRECT",
            description = "Transfinite telemetric engine with post-quantum encryption (ML-KEM-1024), structured concurrency in Python Trio, and SRT 8K streaming.",
            keyComponents = listOf("ML-KEM-1024_Σ", "Python Trio Structured Concurrency", "GCP Vertex AI"),
            primaryFunction = "Continuous audit telemetry and secure post-quantum edge processing."
        )
    )
}

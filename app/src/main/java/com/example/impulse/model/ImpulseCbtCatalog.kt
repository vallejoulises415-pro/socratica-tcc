package com.example.impulse.model

data class OfflineCbtGuidance(
    val loopSummary: String,
    val socraticQuestions: List<String>,
    val alternativeThoughts: List<String>
)

data class SubstitutionIdea(
    val title: String,
    val durationLabel: String,
    val whyItHelps: String
)

data class GroundingStep(
    val id: String,
    val countLabel: String,
    val senseTitle: String,
    val prompt: String
)

data class SublimationOption(
    val id: String,
    val title: String,
    val description: String,
    val categoryLabel: String
)

data class ThoughtPatternSummary(
    val totalLogs: Int,
    val stoppedCount: Int,
    val topPlace: String?,
    val topEmotion: String?,
    val topBodySensation: String?,
    val topTool: String?
)

object ImpulseCbtCatalog {

    val commonImpulsiveBehaviors: List<String> = listOf(
        "Consumo compulsivo de pornografía",
        "Masturbación compulsiva para calmar estrés",
        "Sexting o chats impulsivos",
        "Búsqueda compulsiva en apps de citas",
        "Consumo de contenido erótico de madrugada",
        "Encuentros sexuales sin deseo genuino"
    )

    val commonReleaseMethods: List<String> = listOf(
        "Usar la conducta sexual como anestesia rápida",
        "Scrolling nocturno buscando estímulo",
        "Aislarme en la habitación con el teléfono",
        "Fantasear para escapar de un problema",
        "Evitar conversaciones o límites pendientes",
        "Comer o picar por ansiedad",
        "Autocrítica dura que reinicia el impulso"
    )

    val permissionThoughts: List<String> = listOf(
        "Solo 5 minutos para bajar el estrés",
        "Hoy fue un día pesado, me lo merezco",
        "Si no lo hago no podré dormir",
        "Ya empecé, da igual seguir",
        "Nadie se entera y necesito desconectarme"
    )

    val grounding54321Steps: List<GroundingStep> = listOf(
        GroundingStep(
            id = "g5",
            countLabel = "5",
            senseTitle = "Cosas que ves",
            prompt = "Nombra en voz baja 5 objetos concretos, colores o formas en esta habitación."
        ),
        GroundingStep(
            id = "g4",
            countLabel = "4",
            senseTitle = "Cosas que tocas",
            prompt = "Nota 4 texturas reales: la ropa, la silla, tus pies en el piso o el aire en la piel."
        ),
        GroundingStep(
            id = "g3",
            countLabel = "3",
            senseTitle = "Sonidos que escuchas",
            prompt = "Identifica 3 sonidos cercanos o lejanos sin juzgarlos (tráfico, reloj, respiración)."
        ),
        GroundingStep(
            id = "g2",
            countLabel = "2",
            senseTitle = "Aromas que percibes",
            prompt = "Busca 2 olores del entorno o toma una inhalación consciente junto a algo fresco."
        ),
        GroundingStep(
            id = "g1",
            countLabel = "1",
            senseTitle = "Sabor o contacto firme",
            prompt = "Bebe un sorbo de agua fría o presiona los pies contra el suelo diciendo: «estoy aquí»."
        )
    )

    val quickSomaticResets: List<String> = listOf(
        "Agua fría en rostro o muñecas durante 20 segundos para activar el reflejo de calma.",
        "Suelta mandíbula, lengua y hombros; exhala más largo de lo que inhalas.",
        "Apoya ambos pies planos en el suelo y empuja suavemente durante 10 segundos."
    )

    val sublimationOptions: List<SublimationOption> = listOf(
        SublimationOption(
            id = "sub_partner_intimacy",
            title = "Intimidad sexual consciente y consensuada con pareja",
            description = "Moverte desde el afecto, la presencia y el cuidado mutuo, no desde la prisa ni la anestesia emocional.",
            categoryLabel = "Deseo relacional"
        ),
        SublimationOption(
            id = "sub_mindful_self",
            title = "Autoexploración sexual consciente y sin compulsión",
            description = "Pausada, sin pantallas y elegida en calma solo cuando nace de deseo genuino y no de escapar del malestar.",
            categoryLabel = "Deseo propio"
        ),
        SublimationOption(
            id = "sub_honest_talk",
            title = "Conversación afectiva o erótica honesta con la pareja",
            description = "Expresar deseos reales, ternura, necesidades no dichas y límites claros en un espacio de respeto.",
            categoryLabel = "Vínculo"
        ),
        SublimationOption(
            id = "sub_physical_energy",
            title = "Canalizar la energía en movimiento físico intenso",
            description = "Entrenar fuerza, correr, caminar rápido o bailar para transformar la activación corporal en vitalidad.",
            categoryLabel = "Energía corporal"
        ),
        SublimationOption(
            id = "sub_creative_project",
            title = "Canalizar en creación o proyecto personal con sentido",
            description = "Escribir, hacer música, diseñar o avanzar 20 minutos en algo que realmente te importe construir.",
            categoryLabel = "Propósito"
        )
    )

    val realDesireVsImpulseFilter: List<String> = listOf(
        "¿Esto nace de calma y deseo libre, o de querer anestesiar tensión, presión o preocupación?",
        "¿Cómo me voy a sentir en mi cuerpo y en mi respeto propio 30 minutos después?",
        "¿Esta elección se alinea con la vida afectiva y sexual que sí quiero cultivar?"
    )

    val commonPlaces: List<String> = listOf(
        "Cama / dormitorio",
        "Baño",
        "Escritorio / trabajo",
        "Sala en soledad",
        "Otro lugar"
    )

    val commonEmotions: List<String> = listOf(
        "Ansiedad",
        "Estrés",
        "Soledad",
        "Aburrimiento",
        "Frustración",
        "Tristeza",
        "Vergüenza",
        "Culpa",
        "Enojo",
        "Excitación impulsiva",
        "Vacío"
    )

    val commonBodySensations: List<String> = listOf(
        "Inquietud en el pecho",
        "Corazón acelerado",
        "Tensión en mandíbula o cuello",
        "Calor o hormigueo",
        "Pesadez o cansancio",
        "Nudo en el estómago",
        "Impulso en las manos",
        "Respiración corta"
    )

    val commonInterruptionTools: List<String> = listOf(
        "Respiración lenta / suspiro fisiológico",
        "Grounding 5–4–3–2–1",
        "Postergación de 10 minutos",
        "Dejar el celular en otro cuarto",
        "Cambiar de habitación o salir",
        "Agua fría en rostro o muñecas",
        "Sustitución física (caminar / entrenar)",
        "Sublimación hacia actividad deseada",
        "Escribir lo que siento"
    )

    val commonDuringPhrases: List<String> = listOf(
        "Solo un momento y ya paro",
        "Necesito desconectar la cabeza ahora",
        "Nadie se va a dar cuenta",
        "Ya empecé, qué más da seguir",
        "Merezco aliviar esta presión"
    )

    val commonClosingPhrases: List<String> = listOf(
        "Este episodio me da información, no me define.",
        "No perdí mi progreso: hoy ajusto el plan para el próximo detonante.",
        "Reconozco la necesidad real que pedía atención debajo del impulso.",
        "Logré darme un respiro y cuidar mi decisión.",
        "Puedo pedir ayuda o expresar lo que necesito con calma."
    )

    fun defaultRewards(): List<TokenReward> = listOf(
        TokenReward(
            id = "default_3",
            title = "Pausa consciente de 30 minutos",
            description = "Un café tranquilo, música favorita o lectura sin culpas ni pantallas de prisa.",
            costTokens = 3,
            isCustom = false
        ),
        TokenReward(
            id = "default_7",
            title = "Salida o plan recreativo sano",
            description = "Cine, caminata larga, comida especial o tarde de hobby que disfrutes.",
            costTokens = 7,
            isCustom = false
        ),
        TokenReward(
            id = "default_14",
            title = "Compra o cuidado personal elegido",
            description = "Un libro, ropa cómoda, accesorio deportivo o detalle para tu bienestar.",
            costTokens = 14,
            isCustom = false
        ),
        TokenReward(
            id = "default_30",
            title = "Experiencia significativa del mes",
            description = "Una escapada de fin de semana, taller o regalo planeado por sostener tus valores.",
            costTokens = 30,
            isCustom = false
        )
    )

    fun buildOfflineRestructuringGuidance(
        behavior: String,
        drivers: List<UnderlyingDriver>,
        releaseMethods: List<String>,
        permissionThought: String
    ): OfflineCbtGuidance {
        val cleanBehavior = behavior.trim().ifBlank { "la conducta impulsiva" }
        val activeDrivers = drivers.ifEmpty { listOf(UnderlyingDriver.TENSION) }
        val driversText = activeDrivers.joinToString(", ") { it.labelEs.lowercase() }
        val methodsText = if (releaseMethods.isEmpty()) {
            "alivio rápido automático"
        } else {
            releaseMethods.take(3).joinToString(", ") { it.lowercase() }
        }

        val loopSummary =
            "Cuando aparece $driversText, tu mente busca alivio rápido mediante $methodsText, " +
                "lo que empuja hacia «$cleanBehavior». Eso reduce la tensión unos minutos, " +
                "pero la raíz sigue intacta y suele regresar con cansancio o autocrítica."

        val phraseContext = permissionThought.trim().ifBlank { "«solo un momento para desconectarme»" }
        val socraticQuestions = listOf(
            "Si evaluamos la frase $phraseContext con hechos: ¿realmente resuelve la raíz de $driversText o solo la tapa un rato?",
            "Pensando en 30 minutos después: ¿qué efecto suele dejarte repetir «$cleanBehavior» frente a hacer una pausa de 10 minutos?",
            "Debajo de $driversText, ¿qué necesidad legítima te está pidiendo atención hoy (${activeDrivers.first().underlyingNeedHint.lowercase()})?"
        )

        val alternatives = mutableListOf<String>()
        if (UnderlyingDriver.TENSION in activeDrivers) {
            alternatives.add("Esta tensión física es intensa, pero baja sola si la descargo respirando o moviendo el cuerpo; no necesito ceder al impulso.")
        }
        if (UnderlyingDriver.PRESSURE in activeDrivers) {
            alternatives.add("Puedo bajar la exigencia y tomarme un descanso real hoy sin anestesiarme con una conducta que luego me pesa.")
        }
        if (UnderlyingDriver.UNEXPRESSED_NEED in activeDrivers) {
            alternatives.add("Lo que siento no es solo urgencia sexual: hay una necesidad no dicha que merece ser escuchada y cuidada de frente.")
        }
        if (UnderlyingDriver.WORRY in activeDrivers) {
            alternatives.add("Preocuparme o desconectarme no resuelve el pendiente; elijo volver al presente 5 minutos y dar un paso pequeño.")
        }
        if (alternatives.size < 3) {
            alternatives.add("No me prohíbo sentir deseo; elijo posponer este impulso 10 minutos para decidir desde la calma y no desde la urgencia.")
        }
        if (alternatives.size < 3) {
            alternatives.add("Soy más grande que este pico fisiológico: puedo redirigir esta energía hacia una acción que me respete.")
        }

        return OfflineCbtGuidance(
            loopSummary = loopSummary,
            socraticQuestions = socraticQuestions,
            alternativeThoughts = alternatives.take(3)
        )
    }

    fun substitutionSuggestionsFor(
        drivers: List<UnderlyingDriver>,
        intensity: Int
    ): List<SubstitutionIdea> {
        val ideas = mutableListOf<SubstitutionIdea>()
        if (intensity >= 70) {
            ideas.add(
                SubstitutionIdea(
                    title = "Fricción inmediata: dejar el móvil en otra habitación y lavarte el rostro con agua fría",
                    durationLabel = "2 min",
                    whyItHelps = "Corta el acceso automático y baja la activación fisiológica del pico."
                )
            )
        }
        ideas.add(
            SubstitutionIdea(
                title = "Cambiar de habitación y caminar 5 minutos (o subir y bajar escaleras)",
                durationLabel = "5 min",
                whyItHelps = "Rompe la señal ambiental y descarga la agitación motora del impulso."
            )
        )
        if (UnderlyingDriver.TENSION in drivers || drivers.isEmpty()) {
            ideas.add(
                SubstitutionIdea(
                    title = "Serie rápida de descarga física: 20 sentadillas, plancha o estiramiento profundo",
                    durationLabel = "3 min",
                    whyItHelps = "Libera la tensión muscular real acumulada sin entrar al bucle."
                )
            )
            ideas.add(
                SubstitutionIdea(
                    title = "Ducha tibia o fresca dejando el teléfono fuera del baño",
                    durationLabel = "5–8 min",
                    whyItHelps = "Cambia el estímulo sensorial y marca un reinicio físico claro."
                )
            )
        }
        if (UnderlyingDriver.PRESSURE in drivers) {
            ideas.add(
                SubstitutionIdea(
                    title = "Descarga en papel: anota las 3 cosas que te presionan y elige solo 1 para mañana",
                    durationLabel = "4 min",
                    whyItHelps = "Reduce la sobrecarga mental que dispara el deseo de escapar."
                )
            )
        }
        if (UnderlyingDriver.UNEXPRESSED_NEED in drivers) {
            ideas.add(
                SubstitutionIdea(
                    title = "Escribir en 5 líneas qué necesitas pedir o expresar hoy (afecto, descanso o límite)",
                    durationLabel = "5 min",
                    whyItHelps = "Da voz a la necesidad real para que no se convierta en urgencia sexual."
                )
            )
            ideas.add(
                SubstitutionIdea(
                    title = "Enviar un mensaje breve o llamar a una persona de confianza",
                    durationLabel = "3 min",
                    whyItHelps = "Atiende la necesidad de conexión humana en lugar del aislamiento."
                )
            )
        }
        if (UnderlyingDriver.WORRY in drivers) {
            ideas.add(
                SubstitutionIdea(
                    title = "Actividad manual absorbente (preparar una infusión, ordenar un rincón, tocar un instrumento)",
                    durationLabel = "10 min",
                    whyItHelps = "Ocupa las manos y la atención ejecutiva para cortar la rumiación."
                )
            )
        }
        if (ideas.none { it.title.contains("infusión") }) {
            ideas.add(
                SubstitutionIdea(
                    title = "Preparar agua fría o infusión y beberla despacio lejos de pantallas",
                    durationLabel = "4 min",
                    whyItHelps = "Reemplaza el ritual automático por una pausa sensorial calmada."
                )
            )
        }
        return ideas.distinctBy { it.title }.take(6)
    }

    fun analyzeThoughtPatterns(logs: List<AutomaticThoughtCycleLog>): ThoughtPatternSummary? {
        if (logs.isEmpty()) return null
        val stopped = logs.count { it.stoppedImpulse }
        val topPlace = logs.map { it.place.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }?.key
        val allEmotions = logs.flatMap { log ->
            log.emotions + listOfNotNull(log.otherEmotion.trim().takeIf { it.isNotEmpty() })
        }
        val topEmotion = allEmotions.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        val allSensations = logs.flatMap { log ->
            log.bodySensations + listOfNotNull(log.otherSensation.trim().takeIf { it.isNotEmpty() })
        }
        val topSensation = allSensations.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        val allTools = logs.flatMap { log ->
            log.interruptionTools + listOfNotNull(log.otherTool.trim().takeIf { it.isNotEmpty() })
        }
        val topTool = allTools.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

        return ThoughtPatternSummary(
            totalLogs = logs.size,
            stoppedCount = stopped,
            topPlace = topPlace,
            topEmotion = topEmotion,
            topBodySensation = topSensation,
            topTool = topTool
        )
    }

    fun formatThoughtLogForExport(log: AutomaticThoughtCycleLog): String = buildString {
        appendLine("Registro de pensamientos automáticos (Autocontrol)")
        appendLine("Estado: ${if (log.stoppedImpulse) "Impulso detenido a tiempo" else "Episodio analizado para aprender"}")
        appendLine("Conducta sexual impulsiva: ${log.impulsiveBehavior.ifBlank { "—" }}")
        appendLine("Momento: ${log.momentLabel.ifBlank { "—" }}")
        appendLine("Lugar: ${log.place.ifBlank { "—" }}")
        appendLine("Situación inicial: ${log.triggerSituation.ifBlank { "—" }}")
        appendLine("Frases durante la conducta: ${log.phrasesDuringBehavior.ifBlank { "—" }}")
        val emotionsJoined = (log.emotions + listOfNotNull(log.otherEmotion.trim().takeIf { it.isNotEmpty() }))
            .joinToString(", ")
            .ifBlank { "—" }
        appendLine("Emociones (${log.emotionIntensity}/100): $emotionsJoined")
        val sensationsJoined = (log.bodySensations + listOfNotNull(log.otherSensation.trim().takeIf { it.isNotEmpty() }))
            .joinToString(", ")
            .ifBlank { "—" }
        appendLine("Sensaciones corporales: $sensationsJoined")
        val toolsJoined = (log.interruptionTools + listOfNotNull(log.otherTool.trim().takeIf { it.isNotEmpty() }))
            .joinToString(", ")
            .ifBlank { "—" }
        appendLine("Herramientas para cortar la situación: $toolsJoined")
        appendLine("Qué pasa después: ${log.whatHappenedAfter.ifBlank { "—" }}")
        appendLine("Qué me digo al final del ciclo: ${log.closingSelfTalk.ifBlank { "—" }}")
        if (log.aiReflection.isNotBlank()) {
            appendLine("Reflexión TCC: ${log.aiReflection}")
        }
    }.trim()
}

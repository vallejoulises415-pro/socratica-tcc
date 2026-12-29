package com.example.model

import java.text.Normalizer

data class ManipulationTacticGuide(
    val id: String,
    val name: String,
    val shortTag: String,
    val howItSounds: String,
    val psychoanalyticKey: String,
    val cbtCounterMove: String
)

data class ManipulationSignalHit(
    val tacticId: String,
    val tacticName: String,
    val matchedCue: String
)

object ManipulationDetector {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

    val tacticsCatalog: List<ManipulationTacticGuide> = listOf(
        ManipulationTacticGuide(
            id = "gaslighting",
            name = "Gaslighting (luz de gas)",
            shortTag = "Gaslighting",
            howItSounds = "«Eso nunca pasó», «estás exagerando», «te lo inventas» o «tu memoria siempre falla».",
            psychoanalyticKey = "Distorsiona tu prueba de realidad y proyecta la confusión para que dudes de tu propio juicio (yo debilitado frente a la autoridad externa).",
            cbtCounterMove = "Ancla de Realidad: registra hechos literales (fecha, lugar, frase exacta) y valida tu percepción con evidencia objetiva antes de responder."
        ),
        ManipulationTacticGuide(
            id = "darvo",
            name = "DARVO (invertir víctima y ofensor)",
            shortTag = "DARVO",
            howItSounds = "Cuando señalas un daño, niega, ataca y terminas pidiendo perdón tú («mira cómo me haces sentir al reclamármelo»).",
            psychoanalyticKey = "Identificación proyectiva e inversión de roles: deposita en ti la culpa superyoica para evitar asumir su propia agresión.",
            cbtCounterMove = "Desarme + No-JADE: no te justifiques, no discutas, no te defiendas ni sobre-expliques; vuelve al hecho original en una sola frase breve."
        ),
        ManipulationTacticGuide(
            id = "guilt_fog",
            name = "Chantaje emocional y culpa (FOG)",
            shortTag = "Culpa / FOG",
            howItSounds = "«Después de todo lo que hice por ti», «si me quisieras harías esto», «me vas a enfermar» o «qué egoísta».",
            psychoanalyticKey = "Activa el superyó punitivo y el miedo temprano al abandono o rechazo para doblegar tu autonomía.",
            cbtCounterMove = "Regla anti-FOG 24 h: separa emoción de deber («sentir culpa no prueba que hice algo malo») y aplica compra de tiempo antes de ceder."
        ),
        ManipulationTacticGuide(
            id = "silent_treatment",
            name = "Ley del hielo (castigo silencioso)",
            shortTag = "Ley del hielo",
            howItSounds = "Deja de hablarte, te ignora por horas o días tras un límite o desacuerdo para forzarte a ceder primero.",
            psychoanalyticKey = "Retirada objetal punitiva que reactiva la angustia de separación y empuja a la sumisión para recuperar el vínculo.",
            cbtCounterMove = "Límite tranquilo + pausa: nombra que hablarás cuando haya disposición respetuosa y retoma tu rutina sin perseguir ni rogar."
        ),
        ManipulationTacticGuide(
            id = "love_bombing",
            name = "Love bombing y refuerzo intermitente",
            shortTag = "Intermitente",
            howItSounds = "Alternancia de afecto extremo, idealización o promesas con frialdad súbita, desprecio o migajas de atención.",
            psychoanalyticKey = "Escisión e idealización inicial que alimenta la compulsión a la repetición intentando «recuperar» al objeto bueno.",
            cbtCounterMove = "Registro conductual de consistencia: evalúa patrones repetidos en semanas (no el pico romántico aislado) y reduce tu exposición impulsiva."
        ),
        ManipulationTacticGuide(
            id = "minimization",
            name = "Minimización e invalidación",
            shortTag = "Minimización",
            howItSounds = "«Era solo una broma», «qué sensible eres», «no aguantas nada» o «siempre haces un drama».",
            psychoanalyticKey = "Ataque a la validez afectiva que induce aislamiento del afecto o vergüenza por sentir incomodidad legítima.",
            cbtCounterMove = "Validación propia + Banco de Niebla: reconoce tu emoción como dato válido y di con calma «puede ser tu opinión; a mí no me parece gracioso»."
        ),
        ManipulationTacticGuide(
            id = "triangulation",
            name = "Triangulación y comparaciones",
            shortTag = "Triangulación",
            howItSounds = "Mete a terceros en el conflicto («mi ex sí», «todos opinan que tú…», «otros sí me entienden») para generar celos o duda.",
            psychoanalyticKey = "Fomenta rivalidad edípica/narcisista e inseguridad relacional para mantener el control triangular sobre tu autoestima.",
            cbtCounterMove = "Encuadre directo: no compitas ni investigues a terceros; di «hablo de lo que pasa entre tú y yo, no de otras personas»."
        ),
        ManipulationTacticGuide(
            id = "false_urgency",
            name = "Falsa urgencia y presión",
            shortTag = "Falsa urgencia",
            howItSounds = "«Si no decides ya…», «respóndeme ahora mismo o se acabó», sin dejarte pensar ni consultar con calma.",
            psychoanalyticKey = "Satura la función reflexiva del yo para bloquear el pensamiento secundario y forzar una descarga impulsiva.",
            cbtCounterMove = "Protocolo STOP + Compra de tiempo: «Si necesito decidir bajo presión ahora mismo, mi respuesta es no; lo reviso mañana»."
        ),
        ManipulationTacticGuide(
            id = "moving_goalposts",
            name = "Mover la portería",
            shortTag = "Reglas móviles",
            howItSounds = "Cuando cumples una condición o cambio, inmediatamente exige otra distinta: «nunca es suficiente».",
            psychoanalyticKey = "Mantiene un ideal del yo inalcanzable para cronificar la sensación de deuda e insuficiencia.",
            cbtCounterMove = "Contrato conductual observable: fija por escrito el acuerdo concreto y, si cambia la meta, detén el esfuerzo extra hasta renegociar."
        ),
        ManipulationTacticGuide(
            id = "double_bind_isolation",
            name = "Doble vínculo y aislamiento",
            shortTag = "Aislamiento",
            howItSounds = "«Haga lo que haga pierdo», «nadie te va a querer como yo», «tu familia te llena la cabeza» o frena tus redes de apoyo.",
            psychoanalyticKey = "Cierra la salida simbólica y debilita tus objetos internos de apoyo para sostener la dependencia exclusiva.",
            cbtCounterMove = "Red externa de contraste: conserva al menos 1–2 vínculos de confianza fuera de la relación y verifica tu realidad con ellos."
        )
    )

    private val tacticCueRules: List<Pair<String, List<String>>> = listOf(
        "gaslighting" to listOf(
            "estas exagerando",
            "exagerando",
            "eso nunca paso",
            "nunca paso",
            "nunca dije",
            "estas loco",
            "estas loca",
            "te lo inventas",
            "lo inventas",
            "te lo imaginaste",
            "tu memoria falla",
            "no fue para tanto",
            "estas paranoico",
            "estas paranoica"
        ),
        "darvo" to listOf(
            "termino pidiendo perdon",
            "termino pidiendole perdon",
            "termino disculpandome",
            "me da la vuelta",
            "le da la vuelta",
            "se hace la victima",
            "se hace el victima",
            "termina siendo mi culpa",
            "siempre acabo pidiendo perdon",
            "yo termino siendo el malo",
            "yo termino siendo la mala"
        ),
        "guilt_fog" to listOf(
            "despues de todo lo que hice",
            "todo lo que hice por ti",
            "si me quisieras",
            "si de verdad me quisieras",
            "por tu culpa",
            "me vas a enfermar",
            "me haces dano",
            "egoista",
            "malagradecido",
            "malagradecida",
            "me debes",
            "desagradecido",
            "desagradecida"
        ),
        "silent_treatment" to listOf(
            "ley del hielo",
            "deja de hablarme",
            "me deja de hablar",
            "me ignora",
            "castigo silencioso",
            "dias sin hablarme",
            "no me habla",
            "me aplica silencio",
            "me bloquea cada vez"
        ),
        "love_bombing" to listOf(
            "frio y caliente",
            "carino y frialdad",
            "al principio era perfecto",
            "al principio era perfecta",
            "migajas",
            "me llena de halagos",
            "love bombing",
            "un dia me adora",
            "me trata increible y luego"
        ),
        "minimization" to listOf(
            "era solo una broma",
            "era una broma",
            "era broma",
            "que sensible",
            "demasiado sensible",
            "no aguantas nada",
            "dramatic",
            "sin sentido del humor",
            "te ofendes por todo",
            "no es para tanto"
        ),
        "triangulation" to listOf(
            "me compara con",
            "otros si",
            "otras si",
            "su ex",
            "mi ex",
            "pone a todos en mi contra",
            "todos dicen que yo",
            "todo el mundo opina que",
            "sus amigos dicen que"
        ),
        "false_urgency" to listOf(
            "si no decides ya",
            "ahora mismo o",
            "no me deja pensar",
            "tengo que decidir ya",
            "me presiona para responder",
            "o me contestas ya",
            "si cuelgas se acaba",
            "es ahora o nunca"
        ),
        "moving_goalposts" to listOf(
            "nunca es suficiente",
            "cambia las reglas",
            "cuando cumplo pide mas",
            "siempre falta algo",
            "nada le basta",
            "nunca le parece bien",
            "cambia lo que pide"
        ),
        "double_bind_isolation" to listOf(
            "nadie te va a querer",
            "tu familia te llena la cabeza",
            "haga lo que haga pierdo",
            "no quiere que vea a",
            "no me deja ver a",
            "me aleja de mis amigos",
            "me aisla",
            "solo me tienes a mi",
            "sin mi no eres nada"
        )
    )

    fun normalizeText(raw: String): String {
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(normalized, "").lowercase()
    }

    fun analyzeSignals(text: String): List<ManipulationSignalHit> {
        return analyzeSignals(listOf(text))
    }

    fun analyzeSignals(texts: List<String>): List<ManipulationSignalHit> {
        if (texts.isEmpty()) return emptyList()
        val combined = normalizeText(texts.joinToString("\n"))
        if (combined.isBlank()) return emptyList()

        val tacticById = tacticsCatalog.associateBy { it.id }
        val hits = mutableListOf<ManipulationSignalHit>()
        val seenTactics = mutableSetOf<String>()

        for ((tacticId, cues) in tacticCueRules) {
            if (tacticId in seenTactics) continue
            val matched = cues.firstOrNull { cue -> cue in combined }
            if (matched != null) {
                val guide = tacticById[tacticId]
                if (guide != null) {
                    seenTactics.add(tacticId)
                    hits.add(
                        ManipulationSignalHit(
                            tacticId = guide.id,
                            tacticName = guide.name,
                            matchedCue = matched
                        )
                    )
                }
            }
        }
        return hits
    }

    fun formatHintsForPrompt(hits: List<ManipulationSignalHit>): String {
        if (hits.isEmpty()) {
            return "Ninguna señal léxica obvia todavía; sigue invitando a describir hechos y frases literales."
        }
        return hits.joinToString("\n") { hit ->
            "- ${hit.tacticName} (indicio textual: «${hit.matchedCue}»)"
        }
    }
}

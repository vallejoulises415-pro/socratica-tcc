package com.example.model

enum class ToolCategory(val labelEs: String, val shortLabelEs: String) {
    BOUNDARIES("Límites asertivos", "Límites"),
    IMPULSE("Control de impulsos", "Impulsos"),
    MANIPULATION("Ante manipulación", "Manipulación");

    companion object {
        fun fromRaw(raw: String?): ToolCategory? = when (raw?.trim()?.uppercase()) {
            "BOUNDARIES" -> BOUNDARIES
            "IMPULSE" -> IMPULSE
            "MANIPULATION" -> MANIPULATION
            "BOTH" -> BOUNDARIES
            else -> null
        }
    }
}

data class PracticalTool(
    val id: String,
    val category: ToolCategory,
    val title: String,
    val whenToUse: String,
    val steps: List<String>,
    val scriptExample: String,
    val chatPracticePrompt: String
)

object PracticalToolsCatalog {

    val allTools: List<PracticalTool> = listOf(
        // BOUNDARIES
        PracticalTool(
            id = "dear_man",
            category = ToolCategory.BOUNDARIES,
            title = "Fórmula DEAR MAN (4 pasos)",
            whenToUse = "Cuando necesitas pedir un cambio o poner un límite claro sin explotar ni ceder por culpa.",
            steps = listOf(
                "Describir el hecho concreto sin juzgar ni etiquetar.",
                "Expresar cómo te afecta en primera persona («yo siento…»).",
                "Asertar el límite o petición exacta en una sola frase.",
                "Reforzar el beneficio mutuo o indicar la consecuencia que depende de ti."
            ),
            scriptExample = "Cuando me pides tareas fuera de mi horario (D), me saturo y bajo mi atención (E). Hoy necesito desconectarme a las 7 p. m. (A); así mañana te entrego todo con mejor calidad (R).",
            chatPracticePrompt = "Quiero practicar la fórmula DEAR MAN para poner un límite concreto. Ayúdame a armar el guion paso a paso."
        ),
        PracticalTool(
            id = "disco_rayado",
            category = ToolCategory.BOUNDARIES,
            title = "Disco rayado (sin sobre-explicar)",
            whenToUse = "Cuando la otra persona insiste, minimiza tu límite o intenta negociarlo para que cedas.",
            steps = listOf(
                "Formula una negativa breve, amable y cerrada (sin justificarte de más).",
                "Si insisten, valida brevemente sin ceder el límite.",
                "Repite exactamente la misma idea con tono sereno y firme.",
                "Cierra el tema o cambia de acción si continúan presionando."
            ),
            scriptExample = "Entiendo que sea urgente para ti, y esta vez no puedo hacerme cargo. Gracias por comprender.",
            chatPracticePrompt = "Me cuesta sostener un «no» cuando insisten. Quiero practicar el disco rayado con una situación real que estoy viviendo."
        ),
        PracticalTool(
            id = "compra_tiempo",
            category = ToolCategory.BOUNDARIES,
            title = "Compra de tiempo ante presión",
            whenToUse = "Cuando sientes urgencia o culpa inmediata por decir «sí» en el momento.",
            steps = listOf(
                "No respondas en automático ante favores, compromisos o presiones.",
                "Usa una frase puente para darte margen (al menos 2 a 24 horas).",
                "Revisa con calma tu energía, agenda y prioridad real.",
                "Responde luego con un «sí» acotado o un «no» limpio."
            ),
            scriptExample = "Déjame revisar cómo voy de tiempo y energía y te confirmo hoy a las 6 p. m., ¿te parece?",
            chatPracticePrompt = "Suelo decir «sí» por culpa o presión inmediata. Ayúdame a aplicar la técnica de compra de tiempo en mi caso."
        ),
        PracticalTool(
            id = "limite_trato",
            category = ToolCategory.BOUNDARIES,
            title = "Límite firme ante tono o trato",
            whenToUse = "Cuando hay gritos, ironía, interrupciones o falta de respeto durante una conversación.",
            steps = listOf(
                "Señala la conducta específica observable (no el carácter de la persona).",
                "Define una consecuencia que solo dependa de tu propia conducta (no una amenaza).",
                "Ofrece la puerta para retomar cuando haya calma.",
                "Ejecuta la consecuencia con serenidad si el trato continúa."
            ),
            scriptExample = "Quiero escucharte, pero no voy a seguir hablando mientras haya gritos. Si sube el tono, me retiro 20 minutos y retomamos cuando podamos conversar con respeto.",
            chatPracticePrompt = "Necesito poner un límite firme ante un mal trato o tono agresivo sin explotar ni callarme. Practiquémoslo."
        ),

        // IMPULSE
        PracticalTool(
            id = "stop_90s",
            category = ToolCategory.IMPULSE,
            title = "Protocolo STOP + Regla de 90 segundos",
            whenToUse = "Cuando sientes una ola súbita de ira, urgencia por contestar o impulso físico/verbal.",
            steps = listOf(
                "S · Detente: congela manos, mandíbula y pantalla durante unos segundos.",
                "T · Toma aire: inhala 4 s y exhala lento de 6 a 8 s para bajar activación.",
                "O · Observa: nombra el impulso («estoy sintiendo la urgencia de…») sin obedecerlo.",
                "P · Procede: deja pasar la ola fisiológica de 90 s y elige tu paso según tus valores."
            ),
            scriptExample = "La ola del impulso sube y baja sola en ~90 segundos. No tengo que obedecerla ahora.",
            chatPracticePrompt = "Quiero entrenar el protocolo STOP + 90 segundos para un impulso fuerte que estoy teniendo."
        ),
        PracticalTool(
            id = "urge_surfing_10m",
            category = ToolCategory.IMPULSE,
            title = "Surfear el impulso + Retraso de 10 minutos",
            whenToUse = "Para impulsos compulsivos (revisar el celular, gastar, comer por ansiedad, escribir al ex, postergar).",
            steps = listOf(
                "Ubica exactamente en qué parte del cuerpo sientes la urgencia (pecho, garganta, manos).",
                "Descríbelo como una ola física que crece, llega a su pico y desciende (sin pelear con ella).",
                "Activa un retraso fijo de 10 minutos antes de decidir.",
                "Durante esos 10 minutos haz una actividad puente incompatible (caminar, agua fría, respirar)."
            ),
            scriptExample = "No me prohíbo hacerlo para siempre; solo pospongo la decisión 10 minutos mientras dejo pasar el pico.",
            chatPracticePrompt = "Tengo un impulso repetitivo que me cuesta frenar. Ayúdame a armar una rutina de surfear el impulso y retraso de 10 minutos."
        ),
        PracticalTool(
            id = "plan_si_entonces",
            category = ToolCategory.IMPULSE,
            title = "Plan Si–Entonces + Fricción ambiental",
            whenToUse = "Para prevenir recaídas antes de que aparezca el detonante en momentos de cansancio o estrés.",
            steps = listOf(
                "Identifica el detonante exacto (hora, emoción, lugar o persona).",
                "Escribe una sola regla concreta «Si…, entonces…» observable.",
                "Añade fricción física al impulso (dejar el móvil en otro cuarto, cerrar sesión, silenciar chat).",
                "Reduce la fricción de la conducta sana (dejar agua, tenis, cuaderno o borrador a la mano)."
            ),
            scriptExample = "Si siento ansiedad o ganas de responder impulsivamente después de las 9 p. m., entonces dejaré el teléfono fuera de la habitación y haré 5 minutos de respiración lenta.",
            chatPracticePrompt = "Ayúdame a diseñar un plan Si–Entonces con fricción ambiental para anticiparme a mi detonante principal."
        ),
        PracticalTool(
            id = "tipp_accion_opuesta",
            category = ToolCategory.IMPULSE,
            title = "Regulación somática TIPP / Acción Opuesta (2 min)",
            whenToUse = "Para explosión emocional intensa (TIPP) o parálisis/evitación (Acción Opuesta de 2 minutos).",
            steps = listOf(
                "Explosión (TIPP): moja rostro/muñecas con agua fría 20–30 s y haz doble inhalación + exhalación larga.",
                "Afloja hombros, separa dientes y baja la velocidad al hablar.",
                "Parálisis / Evitación (Acción Opuesta): elige la versión más pequeña de lo que evitas (solo 2 minutos).",
                "Inicia aunque siga la incomodidad; la claridad llega después de moverte."
            ),
            scriptExample = "Primero regulo el cuerpo para recuperar el volante; luego elijo un micro-paso de 2 minutos.",
            chatPracticePrompt = "Quiero aplicar TIPP o Acción Opuesta de 2 minutos a un impulso explosivo o de evitación que estoy sintiendo."
        ),

        // MANIPULATION (PSYCHOANALYSIS + CBT)
        PracticalTool(
            id = "ancla_realidad_gaslighting",
            category = ToolCategory.MANIPULATION,
            title = "Ancla de Realidad vs. Gaslighting (TCC + Psicoanálisis)",
            whenToUse = "Cuando niegan hechos que viviste, minimizan tu memoria o te hacen dudar de tu percepción.",
            steps = listOf(
                "Anota inmediatamente fecha, lugar, frase literal y testigo/captura (registro objetivo).",
                "Clave psicoanalítica: observa si estás debilitando tu propio criterio para preservar un vínculo idealizado.",
                "Nombra internamente la distorsión («intentan reescribir el hecho»).",
                "No debatas sobre quién recuerda mejor; sostén tu percepción y corta el bucle."
            ),
            scriptExample = "Yo recuerdo claramente lo que ocurrió el martes. No necesito convencerte de mi memoria; prefiero mantenernos en el acuerdo concreto de hoy.",
            chatPracticePrompt = "Creo que me están aplicando gaslighting. Ayúdame a construir un ancla de realidad con las frases exactas que escuché."
        ),
        PracticalTool(
            id = "desarme_darvo_no_jade",
            category = ToolCategory.MANIPULATION,
            title = "Desarme de DARVO + Regla No-JADE (TCC)",
            whenToUse = "Cuando al poner un límite la otra persona te ataca, se victimiza y terminas pidiendo perdón tú.",
            steps = listOf(
                "Identifica el giro: Negación → Ataque → Invertir víctima y ofensor (DARVO).",
                "Aplica No-JADE: no te Justifiques, no Argumentes, no te Defiendas, no sobre-Expliques.",
                "Vuelve al punto inicial en una frase neutra sin morder el anzuelo emocional.",
                "Cierra la conversación si el desvío continúa."
            ),
            scriptExample = "Entiendo que te moleste que te lo mencione; aun así, no voy a desviar el tema. Mi límite sigue siendo el mismo y podemos hablarlo en calma más tarde.",
            chatPracticePrompt = "Cada vez que señalo algo que me dolió, la situación se voltea y termino pidiendo perdón. Practiquemos No-JADE contra DARVO."
        ),
        PracticalTool(
            id = "piedra_gris_banco_niebla",
            category = ToolCategory.MANIPULATION,
            title = "Piedra Gris + Banco de Niebla (TCC)",
            whenToUse = "Ante provocaciones, sarcasmos, triangulación o críticas diseñadas para sacarte de quicio.",
            steps = listOf(
                "Piedra Gris: responde breve, aburrido, factual y sin carga emocional ni detalles personales.",
                "Banco de Niebla: concede solo lo posible o neutro sin entregar tu postura ni tu calma.",
                "Evita defender tu reputación frente a comparaciones con terceros.",
                "Redirige la conversación hacia lo operativo o despídete con cortesía."
            ),
            scriptExample = "Puede ser que lo veas así. Hoy no voy a entrar en comparaciones; lo que necesito resolver es la fecha de entrega.",
            chatPracticePrompt = "Quiero practicar Piedra Gris y Banco de Niebla para no caer en provocaciones ni triangulaciones."
        ),
        PracticalTool(
            id = "desidentificacion_proyectiva",
            category = ToolCategory.MANIPULATION,
            title = "Desidentificación Proyectiva: Devolver la Culpa (Psicoanálisis)",
            whenToUse = "Cuando sientes una culpa o vergüenza súbita que no corresponde a tus actos reales.",
            steps = listOf(
                "Haz una pausa corporal y pregúntate: «¿esta culpa es mía o me la depositaron desde fuera?».",
                "Distingue culpa reparadora (por un daño real tuyo) de culpa neurótica/inducida (por poner un límite).",
                "Reconoce el eco antiguo (superyó severo o miedo infantil a decepcionar).",
                "Suelta la obligación de rescatar al otro de su propia incomodidad."
            ),
            scriptExample = "Que la otra persona se enoje con mi límite no significa que le esté haciendo daño. Su reacción es suya; mi cuidado propio es mío.",
            chatPracticePrompt = "Siento mucha culpa cuando digo «no» o me reclaman. Ayúdame a identificar si es identificación proyectiva o culpa inducida."
        ),
        PracticalTool(
            id = "ruptura_refuerzo_intermitente",
            category = ToolCategory.MANIPULATION,
            title = "Romper el Ciclo FOG y Refuerzo Intermitente (Psicoanálisis + TCC)",
            whenToUse = "En vínculos de «frío y caliente», ley del hielo, falsa urgencia o promesas que nunca se sostienen.",
            steps = listOf(
                "Nombra el gancho: Miedo, Obligación o Culpa (FOG) + recompensa intermitente que engancha.",
                "Clave psicoanalítica: observa si intentas «arreglar» hoy un vínculo ambiguo que se repite de tu historia.",
                "Lleva un registro de 14 días de conductas observables (no de disculpas verbales ni picos afectivos).",
                "Aplica regla de pausa de 24 h ante presiones o «todo o nada», y contrasta con tu red externa."
            ),
            scriptExample = "No voy a decidir desde el miedo ni desde una urgencia impuesta. Me tomo 24 horas y evalúo los hechos de las últimas semanas.",
            chatPracticePrompt = "Estoy atrapado en un ciclo de frío y caliente, presión o ley del hielo. Ayúdame a analizarlo con Psicoanálisis y TCC."
        )
    )

    fun forCategory(category: ToolCategory): List<PracticalTool> =
        allTools.filter { it.category == category }
}

package com.example.domain.model

enum class MatchType(
    val label: String,
    val description: String,
    val requiresPatterns: Boolean = true
) {
    ALL(
        label = "Todos",
        description = "Responde a qualquer mensagem recebida (resposta padrão/catch-all)",
        requiresPatterns = false
    ),
    EXACT(
        label = "Correspondência exata",
        description = "A mensagem deve ser exatamente igual ao padrão configurado",
        requiresPatterns = true
    ),
    CONTAINS(
        label = "Conter",
        description = "A mensagem deve conter o texto do padrão em qualquer parte",
        requiresPatterns = true
    ),
    STARTS_WITH(
        label = "Comece com",
        description = "A mensagem deve começar com o padrão configurado",
        requiresPatterns = true
    ),
    ENDS_WITH(
        label = "Termine com",
        description = "A mensagem deve terminar com o padrão configurado",
        requiresPatterns = true
    ),
    IGNORE_CASE(
        label = "Ignorar maiúsculas e minúsculas",
        description = "Correspondência exata sem diferenciar maiúsculas/minúsculas",
        requiresPatterns = true
    ),
    SIMILARITY(
        label = "Correspondência de similaridade",
        description = "Corresponde por proximidade textual (tolerante a erros de digitação)",
        requiresPatterns = true
    ),
    PATTERN_MATCH(
        label = "Combinação de padrões",
        description = "Suporta curingas com * e ? (ex: bom * dia ou cod-????)",
        requiresPatterns = true
    ),
    NOT_MATCH(
        label = "Não corresponde",
        description = "Ativa quando a mensagem NÃO contém nenhum dos padrões configurados",
        requiresPatterns = true
    ),
    CONTAINS_WORD(
        label = "Contém a palavra",
        description = "Corresponde à palavra inteira isolada por espaços ou pontuação",
        requiresPatterns = true
    ),
    WELCOME_MESSAGE(
        label = "Mensagem de boas-vindas",
        description = "Envia para primeira mensagem de um novo contato ou saudação inicial",
        requiresPatterns = false
    ),
    REGEX(
        label = "Expressão Regular (Regex)",
        description = "Validação avançada utilizando expressões regulares",
        requiresPatterns = true
    );

    companion object {
        fun fromString(value: String): MatchType {
            return try {
                valueOf(value.uppercase())
            } catch (_: Exception) {
                when (value.uppercase()) {
                    "ALL", "TODOS" -> ALL
                    "EXACT" -> EXACT
                    "CONTAINS", "CONTER" -> CONTAINS
                    "STARTS_WITH", "COMECE_COM" -> STARTS_WITH
                    "ENDS_WITH", "TERMINE_COM" -> ENDS_WITH
                    "IGNORE_CASE", "IGNORAR_CASE" -> IGNORE_CASE
                    "SIMILARITY", "SIMILARIDADE" -> SIMILARITY
                    "PATTERN_MATCH", "COMBINACAO_PADROES" -> PATTERN_MATCH
                    "NOT_MATCH", "NAO_CORRESPONDE" -> NOT_MATCH
                    "CONTAINS_WORD", "CONTEM_PALAVRA" -> CONTAINS_WORD
                    "WELCOME_MESSAGE", "BOAS_VINDAS" -> WELCOME_MESSAGE
                    "REGEX" -> REGEX
                    else -> CONTAINS
                }
            }
        }
    }
}

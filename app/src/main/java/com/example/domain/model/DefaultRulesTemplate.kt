package com.example.domain.model

object DefaultRulesTemplate {
    val ENTRAR_NW_DEFAULT_TEMPLATE: String = """
Olá #Primeiro_Nome!

Essa é uma mensagem automática 🤖

Em Conecte-se à sua congregação, use as seguintes informações:

NOTA: Nessa tela, na parte inferior toque em Selecionar o idioma (Select Language) e escolha Portuguese (Brazil)

Selecione América do Sul

ID da congregação:

#Congregacao_ID

PIN da congregação:

#PIN_Congregacao

Primeiro nome: #Primeiro_Nome
PIN: #PIN
""".trimIndent()

    val REUNIAO_DEFAULT_TEMPLATE: String = """
Olá #Primeiro_Nome!

Essa é uma mensagem automática 🤖

Este é o link da reunião do Zoom

*Congregação Central de Monte Santo de Minas*

Quinta-feira 19:30

Sábado 19:00

Ingressar na reunião Zoom
https://us02web.zoom.us/j/86489322287?pwd=caU7YSc7F5abYR1PryOqtoZbv8Xd4b.1

ID da reunião: 864 8932 2287
Senha: 123798
""".trimIndent()

    val REUNIAO_PATTERNS = listOf(
        "(?i).*link.*reuni[aã]o.*|.*reuni[aã]o.*link.*",
        "(?i).*zoom.*reuni[aã]o.*|.*reuni[aã]o.*zoom.*",
        "link da reunião",
        "link da reuniao",
        "link reuniao",
        "link reunião",
        "zoom da reunião",
        "zoom da reuniao",
        "zoom reuniao",
        "zoom reunião",
        "zoom da",
        "zoom do",
        "assistir reunião",
        "assistir reuniao",
        "conectar reunião",
        "conectar reuniao"
    )

    val CONGRESSO_DEFAULT_TEMPLATE: String = """
Olá #Primeiro_Nome!

Essa é uma mensagem automática 🤖

*Link do congresso ao vivo*

https://stream.jw.org/4979-2395-1649-8552

*Link do congresso gravado*

https://stream.jw.org/2386-9726-2800-6989
""".trimIndent()

    val CONGRESSO_PATTERNS = listOf(
        "(?s).*link\\s*do\\s*congresso.*",
        "(?s).*zoom\\s*do\\s*congresso.*",
        "link do congresso",
        "link congresso",
        "link para o congresso",
        "zoom do congresso",
        "zoom congresso",
        "assistir congresso",
        "assistir ao congresso"
    )

    val ASSEMBLEIA_DEFAULT_TEMPLATE: String = """
Olá #Primeiro_Nome!

Essa é uma mensagem automática 🤖

*Link da assembleia*

https://stream.jw.org/2386-9726-2800-6989
""".trimIndent()

    val ASSEMBLEIA_PATTERNS = listOf(
        "(?s).*link\\s*da\\s*assembleia.*",
        "(?s).*zoom\\s*da\\s*assembleia.*",
        "link da assembleia",
        "link da assembléia",
        "link assembleia",
        "link assembléia",
        "zoom da assembleia",
        "zoom da assembléia",
        "zoom assembleia",
        "zoom assembléia",
        "assistir assembleia",
        "assistir assembléia"
    )

    val APLICATIVOS_DEFAULT_TEMPLATE: String = """
Olá #Primeiro_Nome!

Essa é uma mensagem automática 🤖

*Aplicativos usados no salão*
Escolha uma opção digitando o número desejado:

1. Nw Publisher
Para enviar o relatório e ver as designações da reunião

2. De Casa em Casa
Usado na pregação de casa em casa
""".trimIndent()

    val APLICATIVOS_PATTERNS = listOf(
        "aplicativo para o salão",
        "aplicativo para o salao",
        "aplicativo do salão",
        "aplicativo do salao",
        "aplicativo do campo",
        "aplicativo para o campo",
        "aplicativo para campo",
        "aplicativo salão",
        "aplicativo salao",
        "aplicativo campo",
        "aplicativos do salão",
        "aplicativos para o salão",
        "aplicativos salão",
        "aplicativos"
    )
}

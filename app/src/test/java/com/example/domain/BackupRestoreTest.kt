package com.example.domain

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.repository.RuleRepository
import com.example.domain.model.AutomationRule
import com.example.domain.model.MatchType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupRestoreTest {

    private lateinit var database: AppDatabase
    private lateinit var ruleRepository: RuleRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        ruleRepository = RuleRepository(database.ruleDao(), database.patternDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `test export and import rules with full metadata`() = runBlocking {
        val rule = AutomationRule(
            name = "Boas-vindas Congregação",
            enabled = true,
            priority = 1,
            matchType = MatchType.CONTAINS,
            patterns = listOf("ola", "bom dia"),
            responseType = "TEXT",
            responseText = "Olá #Primeiro_Nome!",
            connectToSpreadsheet = true,
            spreadsheetUrl = "https://docs.google.com/spreadsheets/d/test",
            spreadsheetIdColumn = "Telefone",
            spreadsheetResultColumn = "Nome, PIN"
        )
        ruleRepository.saveRule(rule)

        val exportedJson = ruleRepository.exportRulesToJson()
        assertTrue(exportedJson.contains("WhatsBot"))
        assertTrue(exportedJson.contains("Boas-vindas Congregação"))

        // Clear and import back
        val rulesBeforeImport = ruleRepository.getAllRulesSync()
        assertEquals(1, rulesBeforeImport.size)

        val importResult = ruleRepository.importRulesFromJson(exportedJson)
        assertTrue(importResult.isSuccess)
        assertEquals(1, importResult.getOrNull())

        val allRules = ruleRepository.getAllRulesSync()
        assertEquals(2, allRules.size)
        assertEquals("https://docs.google.com/spreadsheets/d/test", allRules.last().spreadsheetUrl)
        assertEquals("Telefone", allRules.last().spreadsheetIdColumn)
        assertEquals("Nome, PIN", allRules.last().spreadsheetResultColumn)
    }

    @Test
    fun `test import legacy json array format`() = runBlocking {
        val legacyJson = """
            [
              {
                "name": "Regra Legada",
                "enabled": true,
                "priority": 5,
                "matchType": "EXACT",
                "patterns": ["oi"],
                "responseText": "Resposta teste"
              }
            ]
        """.trimIndent()

        val result = ruleRepository.importRulesFromJson(legacyJson)
        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull())

        val rules = ruleRepository.getAllRulesSync()
        assertEquals(1, rules.size)
        assertEquals("Regra Legada", rules.first().name)
        assertEquals(MatchType.EXACT, rules.first().matchType)
    }

    @Test
    fun `test export and import rules with interactive menus and submenus`() = runBlocking {
        val subSubMenu = com.example.domain.model.MenuDefinition(
            header = "Sub-Submenu Opções",
            footer = "Escolha um número",
            options = listOf(
                com.example.domain.model.MenuOption(number = "1", title = "Detalhe A", responseText = "Resposta A"),
                com.example.domain.model.MenuOption(number = "0", title = "Voltar", action = "BACK")
            )
        )

        val subMenu = com.example.domain.model.MenuDefinition(
            header = "Submenu Suporte",
            footer = "Escolha a categoria",
            options = listOf(
                com.example.domain.model.MenuOption(
                    number = "1",
                    title = "WhatsApp Suporte",
                    description = "Fale com o suporte",
                    subMenu = subSubMenu
                ),
                com.example.domain.model.MenuOption(number = "2", title = "Site Oficial", responseText = "https://example.com")
            )
        )

        val rootMenu = com.example.domain.model.MenuDefinition(
            header = "Menu Principal de Atendimento",
            footer = "Digite o número da opção desejada",
            options = listOf(
                com.example.domain.model.MenuOption(
                    number = "1",
                    title = "Atendimento",
                    description = "Ver opções de suporte",
                    subMenu = subMenu
                ),
                com.example.domain.model.MenuOption(
                    number = "2",
                    title = "Horários",
                    description = "Consulte nossos horários",
                    responseText = "Segunda a Sexta das 8h às 18h"
                )
            )
        )

        val menuRule = AutomationRule(
            name = "Menu Interativo Completo",
            enabled = true,
            priority = 20,
            matchType = MatchType.CONTAINS,
            patterns = listOf("menu", "ajuda"),
            responseType = "MENU",
            responseText = rootMenu.formatForWhatsApp(),
            menuData = rootMenu.toJson()
        )

        ruleRepository.saveRule(menuRule)

        val exportedJson = ruleRepository.exportRulesToJson()
        assertTrue(exportedJson.contains("Menu Interativo Completo"))
        assertTrue(exportedJson.contains("interactiveMenu"))
        assertTrue(exportedJson.contains("Submenu Suporte"))
        assertTrue(exportedJson.contains("Sub-Submenu Opções"))
        assertTrue(exportedJson.contains("Detalhe A"))

        // Clear and re-import
        val count = ruleRepository.importRulesFromJson(exportedJson)
        assertTrue(count.isSuccess)
        assertEquals(1, count.getOrNull())

        val allRules = ruleRepository.getAllRulesSync()
        assertEquals(2, allRules.size)
        val imported = allRules.last()
        assertEquals("MENU", imported.responseType)
        assertTrue(imported.menuData.isNotBlank())

        val parsedMenu = com.example.domain.model.MenuDefinition.fromJson(imported.menuData)
        assertEquals("Menu Principal de Atendimento", parsedMenu.header)
        assertEquals(2, parsedMenu.options.size)

        val opt1 = parsedMenu.options[0]
        assertEquals("Atendimento", opt1.title)
        val importedSub = opt1.subMenu
        org.junit.Assert.assertNotNull(importedSub)
        assertEquals("Submenu Suporte", importedSub?.header)
        assertEquals(2, importedSub?.options?.size)

        val subOpt1 = importedSub?.options?.get(0)
        assertEquals("WhatsApp Suporte", subOpt1?.title)
        val importedDeepSub = subOpt1?.subMenu
        org.junit.Assert.assertNotNull(importedDeepSub)
        assertEquals("Sub-Submenu Opções", importedDeepSub?.header)
        assertEquals("Detalhe A", importedDeepSub?.options?.get(0)?.title)
        assertEquals("Resposta A", importedDeepSub?.options?.get(0)?.responseText)
        assertEquals("0", importedDeepSub?.options?.get(1)?.number)
        assertEquals("BACK", importedDeepSub?.options?.get(1)?.action)
    }
}

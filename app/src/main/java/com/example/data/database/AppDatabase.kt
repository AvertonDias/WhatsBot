package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.entity.AutomationLogEntity
import com.example.data.entity.ContactEntity
import com.example.data.entity.MessageEntity
import com.example.data.entity.RuleEntity
import com.example.data.entity.RulePatternEntity
import com.example.domain.model.MenuDefinition
import com.example.domain.model.MenuOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        RuleEntity::class,
        RulePatternEntity::class,
        ContactEntity::class,
        MessageEntity::class,
        AutomationLogEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun ruleDao(): RuleDao
    abstract fun patternDao(): PatternDao
    abstract fun contactDao(): ContactDao
    abstract fun messageDao(): MessageDao
    abstract fun automationLogDao(): AutomationLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE rules ADD COLUMN menuData TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN isGroup INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "whatsbot_lab.db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Populate default starter rule
                            CoroutineScope(Dispatchers.IO).launch {
                                val database = getInstance(context)
                                populateInitialData(database)
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private suspend fun populateInitialData(database: AppDatabase) {
            val ruleDao = database.ruleDao()
            val patternDao = database.patternDao()

            // Regra 1: Link da Reunião (Zoom)
            val reuniaoRuleId = ruleDao.insertRule(
                RuleEntity(
                    name = "Link da reunião",
                    enabled = true,
                    priority = 80,
                    matchType = "CONTAINS",
                    responseType = "TEXT",
                    responseText = com.example.domain.model.DefaultRulesTemplate.REUNIAO_DEFAULT_TEMPLATE,
                    delayMin = 2,
                    delayMax = 4,
                    applyToGroups = false,
                    applyToPrivate = true,
                    scheduleEnabled = false
                )
            )
            patternDao.insertPatterns(
                com.example.domain.model.DefaultRulesTemplate.REUNIAO_PATTERNS.map {
                    RulePatternEntity(ruleId = reuniaoRuleId, pattern = it)
                }
            )

            // Regra 2: Link do Congresso
            val congressoRuleId = ruleDao.insertRule(
                RuleEntity(
                    name = "Link do congresso",
                    enabled = true,
                    priority = 51,
                    matchType = "CONTAINS",
                    responseType = "TEXT",
                    responseText = com.example.domain.model.DefaultRulesTemplate.CONGRESSO_DEFAULT_TEMPLATE,
                    delayMin = 2,
                    delayMax = 4,
                    applyToGroups = false,
                    applyToPrivate = true,
                    scheduleEnabled = false
                )
            )
            patternDao.insertPatterns(
                com.example.domain.model.DefaultRulesTemplate.CONGRESSO_PATTERNS.map {
                    RulePatternEntity(ruleId = congressoRuleId, pattern = it)
                }
            )

            // Regra 3: Link da Assembleia
            val assembleiaRuleId = ruleDao.insertRule(
                RuleEntity(
                    name = "Link da assembleia",
                    enabled = true,
                    priority = 51,
                    matchType = "CONTAINS",
                    responseType = "TEXT",
                    responseText = com.example.domain.model.DefaultRulesTemplate.ASSEMBLEIA_DEFAULT_TEMPLATE,
                    delayMin = 2,
                    delayMax = 4,
                    applyToGroups = false,
                    applyToPrivate = true,
                    scheduleEnabled = false
                )
            )
            patternDao.insertPatterns(
                com.example.domain.model.DefaultRulesTemplate.ASSEMBLEIA_PATTERNS.map {
                    RulePatternEntity(ruleId = assembleiaRuleId, pattern = it)
                }
            )

            // Regra 4: Aplicativos para o salão (no lugar de Menu de Atendimento)
            val appsRuleId = ruleDao.insertRule(
                RuleEntity(
                    name = "Aplicativos para o salão",
                    enabled = true,
                    priority = 30,
                    matchType = "CONTAINS",
                    responseType = "TEXT",
                    responseText = com.example.domain.model.DefaultRulesTemplate.APLICATIVOS_DEFAULT_TEMPLATE,
                    delayMin = 2,
                    delayMax = 4,
                    applyToGroups = false,
                    applyToPrivate = true,
                    scheduleEnabled = false
                )
            )
            patternDao.insertPatterns(
                com.example.domain.model.DefaultRulesTemplate.APLICATIVOS_PATTERNS.map {
                    RulePatternEntity(ruleId = appsRuleId, pattern = it)
                }
            )

            // Regra 5: Entrar NW (Fluxo Interativo de Consulta de Código da Planilha)
            val entrarNwDefaultTemplate = com.example.domain.model.DefaultRulesTemplate.ENTRAR_NW_DEFAULT_TEMPLATE

            val entrarNwRuleId = ruleDao.insertRule(
                RuleEntity(
                    name = "Entrar NW",
                    enabled = true,
                    priority = 25,
                    matchType = "CONTAINS",
                    responseType = "FLOW",
                    responseText = entrarNwDefaultTemplate,
                    delayMin = 2,
                    delayMax = 4,
                    applyToGroups = false,
                    applyToPrivate = true,
                    recipientTarget = "INDIVIDUALS",
                    connectToSpreadsheet = true,
                    spreadsheetUrl = com.example.domain.spreadsheet.SpreadsheetLookupService.DEFAULT_SPREADSHEET_URL,
                    scheduleEnabled = false
                )
            )

            val entrarNwPatterns = listOf(
                "meu pin",
                "congregation pin",
                "congregation id",
                "id da congregação",
                "id congregacao",
                "id congregação",
                "pin da congregação",
                "pin da congregacao",
                "pin congregação",
                "pin congregacao",
                "codigo",
                "código"
            )
            patternDao.insertPatterns(
                entrarNwPatterns.map { RulePatternEntity(ruleId = entrarNwRuleId, pattern = it) }
            )
        }
    }
}

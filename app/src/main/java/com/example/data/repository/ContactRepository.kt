package com.example.data.repository

import com.example.data.database.ContactDao
import com.example.data.entity.ContactEntity
import com.example.domain.model.IncomingMessage
import kotlinx.coroutines.flow.Flow

class ContactRepository(
    private val contactDao: ContactDao
) {

    fun getAllContacts(): Flow<List<ContactEntity>> = contactDao.getAllContacts()

    suspend fun getContactByName(name: String): ContactEntity? = contactDao.getContactByName(name)

    suspend fun upsertContactFromMessage(message: IncomingMessage): Long {
        val name = message.senderName?.trim()
        if (name.isNullOrBlank()) return -1

        val existing = contactDao.getContactByName(name)
        return if (existing != null) {
            val updated = existing.copy(
                phone = message.senderPhone ?: existing.phone,
                isGroup = message.isGroup,
                updatedAt = System.currentTimeMillis()
            )
            contactDao.updateContact(updated)
            existing.id
        } else {
            val newContact = ContactEntity(
                name = name,
                phone = message.senderPhone,
                isGroup = message.isGroup,
                enabled = true,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            contactDao.insertContact(newContact)
        }
    }

    suspend fun toggleContact(id: Long, enabled: Boolean) {
        contactDao.toggleContactEnabled(id, enabled)
    }

    suspend fun deleteContact(id: Long) {
        contactDao.deleteContact(id)
    }
}

package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.local.dao.PendingActionDao
import com.rendyhd.vicu.data.local.dao.TaskDao
import com.rendyhd.vicu.data.local.entity.TaskEntity

/**
 * Stores what the server answered for a task, unless the task was deleted here while the request was
 * on its way: a delete removes the row and queues itself at once, so an answer that comes later must
 * not bring the row back. Returns whether the row was stored.
 *
 * A delete queues first and removes the row second, and this looks at the queue again after storing,
 * so whichever of the two runs last leaves no row behind.
 */
internal suspend fun TaskDao.upsertUnlessDeleted(entity: TaskEntity, pendingActionDao: PendingActionDao): Boolean {
    if (entity.id in pendingActionDao.getTaskIdsWithPendingDelete()) return false
    upsert(entity)
    if (entity.id !in pendingActionDao.getTaskIdsWithPendingDelete()) return true
    deleteById(entity.id)
    return false
}

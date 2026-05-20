package com.dbmslabs.services

import com.dbmslabs.models.Task

class DependencyResolver(private val taskRepository: TaskRepository) {

    fun resolveDependencies(requestedTaskIds: List<String>): List<Task> {
        val allTasks = taskRepository.getAllTasks().associateBy { it.id }
        val resolvedIds = mutableSetOf<String>()
        val orderedTasks = mutableListOf<Task>()

        fun visit(taskId: String) {
            if (resolvedIds.contains(taskId)) return
            
            val task = allTasks[taskId] ?: throw IllegalArgumentException("Task with ID $taskId not found")
            
            for (dependencyId in task.dependencies) {
                visit(dependencyId)
            }
            
            resolvedIds.add(taskId)
            orderedTasks.add(task)
        }

        for (taskId in requestedTaskIds) {
            visit(taskId)
        }

        return orderedTasks
    }
}

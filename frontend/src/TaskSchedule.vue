<script setup>
import {fmt} from './ui'

defineProps({task:Object})
</script>

<template>
 <div class="task-schedule">
  <p>Початкове планове завершення: {{fmt(task.planned_finish_date)}}</p>
  <p>Поточне прогнозоване завершення: {{fmt(task.forecast_finish)}}</p>
  <p v-if="task.status==='DONE'">Фактичне виконання: {{fmt(task.actual_start_date)}} — {{fmt(task.actual_finish_date)}}</p>
  <p>Залишкова тривалість: {{fmt(task.remaining_duration)}} (робочі дні)</p>
  <p>Залишкова трудомісткість: {{fmt(Math.round(task.remaining_effort_hours))}} год</p>
  <p v-if="task.overdue" class="overdue">Прострочено: минула початкова планова дата завершення, а завдання ще не виконано.</p>
  <template v-if="task.status!=='DONE'">
   <p v-if="task.blockingPredecessors?.length"><strong>Заблоковано</strong>. Початок після завершення робіт: {{task.blockingPredecessors.join(', ')}}.</p>
   <p v-else-if="task.projectStatus!=='IN_PROGRESS'">Оновлення доступне, коли проєкт у роботі.</p>
   <p v-else-if="!task.canUpdateExecution">Початок доступний з {{fmt(task.earliestExecutionDate)}}.</p>
   <p v-else-if="task.status==='TODO'">Можна розпочати виконання.</p>
  </template>
 </div>
</template>

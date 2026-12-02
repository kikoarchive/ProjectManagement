<script setup>
import {ref,computed,watch} from 'vue'
import {fmt} from './ui'
const props=defineProps({rows:Array,cols:Array,filter:String})
const q=ref(''),filterValue=ref(''),sort=ref(''),asc=ref(true),page=ref(1),size=8
const options=computed(()=>[...new Set(props.rows.map(r=>r[props.filter]))])
const matches=computed(()=>props.rows.filter(r=>(filterValue.value===''||r[props.filter]===filterValue.value)&&props.cols.some(([k])=>fmt(r[k]).toLowerCase().includes(q.value.toLowerCase()))).sort((a,b)=>String(a[sort.value]??'').localeCompare(String(b[sort.value]??''),'uk',{numeric:true})*(asc.value?1:-1)))
const pages=computed(()=>Math.max(1,Math.ceil(matches.value.length/size)))
watch([q,filterValue,()=>props.rows],()=>page.value=1)
function order(k){asc.value=sort.value===k?!asc.value:true;sort.value=k}
</script>
<template><div class="panel"><div class="tools"><input v-model="q" placeholder="Пошук" aria-label="Пошук"><select v-if="filter" v-model="filterValue" aria-label="Фільтр"><option value="">Усі значення</option><option v-for="v in options" :value="v">{{fmt(v)}}</option></select><slot name="tools"/></div><div class="scroll"><table><thead><tr><th v-for="[k,title] in cols"><button @click="order(k)">{{title}} {{sort===k?(asc?'↑':'↓'):''}}</button></th><th v-if="$slots.actions">Дії</th></tr></thead><tbody><tr v-for="(r,i) in matches.slice((page-1)*size,page*size)" :key="r.id??i"><td v-for="[k] in cols"><span :class="['status','priority','level'].includes(k)?'badge-value '+r[k]:''">{{fmt(r[k]!=null && ['hours','capacity','excess','daily_work_hours','remaining_effort_hours','planned_effort_hours'].includes(k)?Math.round(r[k]):r[k])}}</span></td><td v-if="$slots.actions"><slot name="actions" :row="r"/></td></tr></tbody></table></div><p v-if="!matches.length" class="empty">Записів не знайдено</p><div class="pager"><span>Записів {{matches.length}}</span><button :disabled="page<=1" @click="page--">Назад</button>{{page}} / {{pages}}<button :disabled="page>=pages" @click="page++">Далі</button></div></div></template>

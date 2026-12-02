<script setup>
import {computed,ref,shallowRef,watch} from 'vue'
import {VueFlow,Handle,MarkerType,Position,useVueFlow} from '@vue-flow/core'
import '@vue-flow/core/dist/style.css'
import '@vue-flow/core/dist/theme-default.css'
import {fmt} from './ui'

const props=defineProps({tasks:Array,approved:Boolean,deadline:String,today:String,duration:Object})
const mode=ref('initial')
const network=ref(null)
const availableWidth=ref(0)
const nodeSizes=shallowRef(new Map())
const {setViewport,viewportHelper}=useVueFlow()
const nodeWidth=172
const estimatedNodeHeight=80
const canvasPadding=32
const minimumZoom=0.85

watch(network,(element,_,onCleanup)=>{
 if(!element)return
 availableWidth.value=element.clientWidth
 const observer=new ResizeObserver(([entry])=>{availableWidth.value=entry.contentRect.width})
 observer.observe(element)
 onCleanup(()=>observer.disconnect())
},{flush:'post'})

function measureNodes(changes){
 const updated=new Map(nodeSizes.value)
 let resized=false
 for(const change of changes){
   if(change.type==='remove'){
     resized=updated.delete(change.id)||resized
   }else if(change.type==='dimensions'&&change.dimensions?.height){
     const previous=updated.get(change.id)
     if(previous?.height===change.dimensions.height&&previous?.width===change.dimensions.width)continue
     updated.set(change.id,change.dimensions)
     resized=true
   }
 }
 if(resized)nodeSizes.value=updated
}
const day=86400000
const dates=computed(()=>[props.today,props.deadline,...props.tasks.flatMap(t=>[t.forecast_start,t.forecast_finish,t.planned_start_date,t.planned_finish_date])].map(Date.parse).filter(Number.isFinite))
const first=computed(()=>Math.min(...dates.value))
const days=computed(()=>1+(Math.max(...dates.value)-first.value)/day)
const step=computed(()=>Math.max(1,Math.ceil(days.value/10)))
function left(date){return (Date.parse(date)-first.value)/day/days.value*100+'%'}
function bar(start,end){return {left:left(start),width:((Date.parse(end)-Date.parse(start))/day+1)/days.value*100+'%'}}
const weekend=computed(()=>((6-new Date(first.value).getUTCDay()+7)%7)/days.value*100+'%')
const slot=t=>mode.value==='initial'?t.initialSlot:t.forecastSlot
const critical=t=>slot(t)?.slack===0
const predecessors=t=>mode.value==='initial'?t.initialPredecessors:t.predecessors
const nodes=computed(()=>{
 const depths=new Map(),columnBottoms=new Map(),tasks=new Map(props.tasks.map(t=>[t.id,t]))
 function depth(t){if(!depths.has(t.id))depths.set(t.id,Math.max(-1,...predecessors(t).filter(p=>tasks.has(p)).map(p=>depth(tasks.get(p))))+1);return depths.get(t.id)}
 return props.tasks.map(t=>{
   const id=String(t.id),column=depth(t),y=columnBottoms.get(column)||0,data=slot(t)
   columnBottoms.set(column,y+(nodeSizes.value.get(id)?.height||estimatedNodeHeight)+32)
   const title=data?[t.name,'Тривалість: '+(data.ef-data.es),'Ранній початок: '+data.es,'Раннє завершення: '+data.ef,'Пізній початок: '+data.ls,'Пізнє завершення: '+data.lf,'Резерв часу: '+data.slack].join('\n'):t.name+'\nЗавершено: '+fmt(t.forecast_finish)
   return {id,data:{title,name:t.name,detail:data?'Тривалість: '+(data.ef-data.es)+' | Резерв: '+data.slack:'Завершено'},sourcePosition:Position.Right,targetPosition:Position.Left,position:{x:column*245,y},style:{width:nodeWidth+'px',borderColor:critical(t)?'#b94840':!data?'#43865a':'#b59b62'}}
 })
})
const canvas=computed(()=>{
 let graphWidth=0,graphHeight=0
 for(const {id,position} of nodes.value){
   const size=nodeSizes.value.get(id)
   graphWidth=Math.max(graphWidth,position.x+(size?.width||nodeWidth))
   graphHeight=Math.max(graphHeight,position.y+(size?.height||estimatedNodeHeight))
 }
 // Wide graphs use native horizontal scrolling once scaling reaches the readability limit.
 const zoom=Math.max(minimumZoom,Math.min(1,(availableWidth.value-2*canvasPadding)/Math.max(graphWidth,1)))
 const width=Math.max(availableWidth.value,Math.ceil(graphWidth*zoom+2*canvasPadding))
 const height=Math.ceil(graphHeight*zoom+2*canvasPadding)
 return {width,height,viewport:{x:(width-graphWidth*zoom)/2,y:(height-graphHeight*zoom)/2,zoom}}
})
watch([canvas,()=>viewportHelper.value.viewportInitialized],([frame,ready])=>{
 if(ready)setViewport(frame.viewport)
},{flush:'post'})
watch([mode,()=>props.tasks[0]?.id],()=>{
 if(network.value)network.value.scrollLeft=0
},{flush:'post'})
const edges=computed(()=>{
 const tasks=new Map(props.tasks.map(t=>[t.id,t]))
 return props.tasks.flatMap(t=>predecessors(t).filter(p=>tasks.has(p)).map(p=>{
   const pred=tasks.get(p),tight=critical(pred)&&critical(t)&&slot(pred).ef===slot(t).es
   const color=tight?'#b94840':'#958c79'
   return {id:p+'-'+t.id,source:String(p),target:String(t.id),type:'smoothstep',style:{stroke:color,strokeWidth:tight?2.4:1.5},markerEnd:{type:MarkerType.ArrowClosed,color}}
 }))
})
</script>
<template>
<section class="panel"><h2>Діаграма Ганта</h2>
<p v-if="!tasks.length">Додайте завдання для розрахунку плану.</p>
<template v-else><div class="chart-key"><span class="bar-key">{{approved?'Початковий план':'Попередній план'}} | <b>Поточний прогноз</b></span><span class="current-key">Сьогодні {{fmt(today)}}</span><span class="due-key">Дедлайн {{fmt(deadline)}}</span><span class="week-key">Вихідні</span></div>
<div class="scroll"><div class="timeline" :style="{'--week':700/days+'%','--weekend':weekend,'--sat':200/days+'%'}">
<div class="axis-label">Завдання</div><div class="axis"><small v-for="n in Math.ceil(days/step)" :style="{left:(n-1)*step/days*100+'%'}">{{fmt(new Date(first+(n-1)*step*day).toISOString()).slice(0,5)}}</small></div>
<template v-for="t in tasks" :key="t.id"><strong class="task-name">{{t.name}}</strong><div class="lanes">
<i :style="bar(t.planned_start_date,t.planned_finish_date)" :title="fmt(t.planned_start_date)+' — '+fmt(t.planned_finish_date)"></i>
<i class="forecast" :style="bar(t.forecast_start,t.forecast_finish)" :title="fmt(t.forecast_start)+' — '+fmt(t.forecast_finish)"></i>
<em :style="{left:left(today)}"></em><em class="deadline" :style="{left:left(deadline)}"></em></div></template></div></div></template></section>
<section v-if="tasks.length" class="panel"><h2>Мережевий графік критичного шляху (CPM)</h2>
<div class="tools"><select v-model="mode" aria-label="Версія графіка"><option value="initial">{{approved?'Початковий план':'Попередній план'}}</option><option value="forecast">Поточний прогноз</option></select><strong>Тривалість проєкту: {{duration[mode]}} робочих днів</strong></div>
<div class="chart-key"><span style="color:#a43932">Критичні роботи та зв’язки</span><span style="color:#806629">Некритичні</span><span v-if="mode==='forecast'" style="color:#38734e">Завершені роботи</span></div>
<small>Час у вузлах подано в робочих днях від початку проєкту. Наведіть вказівник на завдання, щоб побачити строки.</small>
<div ref="network" class="network"><div :style="{width:canvas.width+'px',height:canvas.height+'px'}">
<VueFlow :nodes="nodes" :edges="edges" :min-zoom="minimumZoom" :max-zoom="1"
 :nodes-connectable="false" :nodes-draggable="false" :pan-on-drag="false"
 :zoom-on-scroll="false" :zoom-on-pinch="false" :zoom-on-double-click="false" :prevent-scrolling="false"
 @nodes-change="measureNodes">
<template #node-default="{data}"><div class="network-node" :title="data.title"><strong>{{data.name}}</strong><small>{{data.detail}}</small></div><Handle type="target" :position="Position.Left"/><Handle type="source" :position="Position.Right"/></template>
</VueFlow></div></div></section>
</template>
<style scoped>
.network{overflow-x:auto}
.network-node{overflow-wrap:anywhere}
</style>

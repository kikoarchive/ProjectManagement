<script setup>
import {ref,watch,onMounted,onBeforeUnmount} from 'vue'
import Chart from 'chart.js/auto'
const props=defineProps({names:Array,planned:Array,actual:Array})
const canvas=ref();let chart
function draw(){chart?.destroy();chart=new Chart(canvas.value,{type:'bar',data:{labels:props.names,datasets:[{label:'План, %',data:props.planned,backgroundColor:'#ffbc42'},{label:'Факт, %',data:props.actual,backgroundColor:'#43865a'}]},options:{maintainAspectRatio:false,scales:{y:{min:0,max:100}}}})}
onMounted(draw);watch(()=>[props.names,props.planned,props.actual],draw);onBeforeUnmount(()=>chart?.destroy())
</script><template><div class="chart"><canvas ref="canvas"></canvas></div></template>

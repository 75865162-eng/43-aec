<template>
	<el-dialog v-model="visible" title="编辑授权凭证" width="600px" destroy-on-close>
		<!-- SP-API 凭证分区 -->
		<template v-if="form.id">
			<el-alert type="info" show-icon
				title="仅更新 SP-API 的 LWA 凭证与 Refresh Token；留空的项保持原值不变。店铺、区域、Seller ID 不会被修改。"
				style="margin-bottom:16px" />
			<el-form :model="form" label-width="140px">
				<el-form-item label="店铺名称">
					<el-input v-model="form.groupName" readonly></el-input>
				</el-form-item>
				<el-form-item label="区域">
					<el-input v-model="form.regionName" readonly></el-input>
				</el-form-item>
				<el-form-item label="Seller ID">
					<el-input v-model="form.sellerid" readonly></el-input>
				</el-form-item>
				<el-form-item label="LWA Client Id">
					<el-input v-model="form.clientId" placeholder="留空则不修改"></el-input>
				</el-form-item>
				<el-form-item label="LWA Client Secret">
					<el-input v-model="form.clientSecret" placeholder="留空则不修改" show-password></el-input>
				</el-form-item>
				<el-form-item label="Refresh Token">
					<el-input v-model="form.refreshToken" type="textarea" :rows="2" placeholder="留空则不修改"></el-input>
				</el-form-item>
			</el-form>
		</template>
		<el-alert v-else type="warning" show-icon title="该区域尚未完成 SP-API 授权，仅可编辑下方广告凭证。" style="margin-bottom:16px" />

		<el-divider content-position="left">广告凭证（LWA 三件套）</el-divider>
		<el-alert type="warning" show-icon
			title="广告 Client Id / Client Secret 按区域共享，修改后会影响该区域所有店铺；三项需同时填写，保存后会立即向 Amazon 验证并换取 Token。"
			style="margin-bottom:16px" />
		<el-form :model="advForm" label-width="140px">
			<el-form-item label="区域">
				<el-input v-model="advForm.regionName" readonly></el-input>
			</el-form-item>
			<el-form-item label="LWA Client Id">
				<el-input v-model="advForm.clientId" placeholder="填写广告 LWA Client Id"></el-input>
			</el-form-item>
			<el-form-item label="LWA Client Secret">
				<el-input v-model="advForm.clientSecret" placeholder="填写广告 LWA Client Secret" show-password></el-input>
			</el-form-item>
			<el-form-item label="Refresh Token">
				<el-input v-model="advForm.refreshToken" type="textarea" :rows="2" placeholder="填写广告 Refresh Token"></el-input>
			</el-form-item>
		</el-form>

		<template #footer>
			<span class="dialog-footer">
				<el-button @click="visible=false">取消</el-button>
				<el-button type="primary" :loading="submitting" @click="submit">保存</el-button>
			</span>
		</template>
	</el-dialog>
</template>

<script setup>
	import {ref, reactive} from "vue";
	import {ElMessage} from "element-plus";
	import authApi from '@/api/amazon/auth/authApi.js';
	import authAdvApi from '@/api/amazon/advertisement/auth/authApi.js';

	const visible = ref(false);
	const submitting = ref(false);
	let form = reactive({
		id:'', groupName:'', regionName:'', sellerid:'',
		clientId:'', clientSecret:'', refreshToken:''
	});
	let advForm = reactive({
		groupid:'', region:'', regionName:'',
		clientId:'', clientSecret:'', refreshToken:''
	});
	const emit = defineEmits(['done']);

	function show(row, groupName, groupid){
		// SP-API 区
		form.id = row.authid || '';
		form.groupName = groupName || '';
		form.regionName = row.regionname || '';
		form.sellerid = row.sellerid || '';
		form.clientId = '';
		form.clientSecret = '';
		form.refreshToken = '';
		// 广告区
		advForm.groupid = groupid || '';
		advForm.region = row.region || '';
		advForm.regionName = row.regionname || '';
		advForm.clientId = '';
		advForm.clientSecret = '';
		advForm.refreshToken = '';
		visible.value = true;
	}

	async function submit(){
		const spFilled = !!(form.clientId || form.clientSecret || form.refreshToken);
		const advFilled = !!(advForm.clientId || advForm.clientSecret || advForm.refreshToken);
		if(!spFilled && !advFilled){
			ElMessage.warning('请至少填写一项要更新的凭证');
			return;
		}
		if(spFilled && !form.id){
			ElMessage.error('该区域尚未 SP-API 授权，无法编辑 SP-API 凭证');
			return;
		}
		// 广告凭证三项绑定配套，必须同时填写（保存即换 token，留空会导致 token 与 secret 不匹配）
		if(advFilled && !(advForm.clientId && advForm.clientSecret && advForm.refreshToken)){
			ElMessage.warning('广告凭证需同时填写 Client Id、Client Secret 与 Refresh Token 三项');
			return;
		}
		if(advFilled && (!advForm.groupid || !advForm.region)){
			ElMessage.error('未获取到店铺组或区域，无法更新广告凭证');
			return;
		}

		submitting.value = true;
		const msgs = [];
		let allOk = true;
		// SP-API：留空保持原值
		if(spFilled){
			try{
				const res = await authApi.updateCredentials({
					id: form.id,
					clientId: form.clientId,
					clientSecret: form.clientSecret,
					refreshToken: form.refreshToken
				});
				const data = res && res.data;
				if(data && data.saveWarnMsg){
					msgs.push('SP-API：' + data.saveWarnMsg);
				}else{
					msgs.push('SP-API 凭证已更新');
				}
			}catch(e){
				allOk = false;
				msgs.push('SP-API 凭证更新失败');
			}
		}
		// 广告：三项必填，提交即换 token + 抓 profile
		if(advFilled){
			try{
				const res = await authAdvApi.saveByRefreshToken({
					groupid: advForm.groupid,
					region: advForm.region,
					clientId: advForm.clientId.trim(),
					clientSecret: advForm.clientSecret.trim(),
					refreshToken: advForm.refreshToken.trim()
				});
				const bizMsg = res && res.data ? String(res.data) : '';
				if(res && (res.code === 200 || res.code === 0) && bizMsg.indexOf('绑定成功') >= 0){
					msgs.push('广告凭证已保存');
				}else{
					allOk = false;
					msgs.push('广告凭证：' + (bizMsg || (res && res.msg) || '保存未生效'));
				}
			}catch(e){
				allOk = false;
				msgs.push('广告凭证更新失败');
			}
		}
		submitting.value = false;
		if(allOk){
			ElMessage.success(msgs.join('；'));
			visible.value = false;
			emit('done');
		}else{
			ElMessage.error(msgs.join('；'));
		}
	}
	defineExpose({ show });
</script>

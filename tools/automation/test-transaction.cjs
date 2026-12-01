const {readFileSync}=require("node:fs");
const assert=require("node:assert/strict");
const vm=require("node:vm");
const {test}=require("node:test");
const code=readFileSync(__dirname+"/github-transaction.js","utf8");
const root="src/main/java/dev/calleviva/workshop/";
const prod=root+"WorkshopLedger.java",testFile=root+"WorkshopGameTests.java";
function fixture(runStatus="success", inject={}) {
  const map=new Map();const calls=[];
  const s={head:"H",tip:"H",lease:null};
  const define=(obj)=>Object.fromEntries(Object.entries(obj).map(([name,fn])=>["mcp__codex_apps__github_"+name,async input=>{
    calls.push([name,input]);
    return {structuredContent:await fn(input)};
  }]));
  const tools=define({
    fetch_commit:()=>({commit:{sha:s.tip}}),
    fetch:({url})=>({content:JSON.stringify(url.includes("actions/runs")?{workflow_runs:[
      {head_sha:"other",head_branch:"work/professions-economy",event:"push",path:".github/workflows/phase0.yml",conclusion:"success"},
      {head_sha:"H",head_branch:"work/professions-economy",event:"push",path:".github/workflows/phase0.yml",conclusion:runStatus}]}
      :url.includes("git/trees")?{tree:[],truncated:false}:{tree:{sha:"T"},parents:[{sha:"P"}]})}),
    fetch_file:()=>({content:"old text\n",sha:"blob",encoding:"utf-8"}),
    create_tree:({base_tree_sha,tree_elements})=>{assert.equal(base_tree_sha,"T");assert.equal(tree_elements.length,2);return {sha:"T1"}},
    create_commit:({parent_sha,tree_sha})=>{assert.deepEqual([parent_sha,tree_sha],["H","T1"]);return {sha:"C"}},
    update_ref:({branch_name,expected_sha,force,sha})=>{
      assert.deepEqual([branch_name,expected_sha,force],["work/professions-economy","H",false]);
      s.tip=sha;return {success:true};
    },...inject});
  const district=vm.runInNewContext(code+"\ndistrict",{tools,store:(k,v)=>map.set(k,v),load:k=>map.get(k)});
  return {district,s,calls};
}
const edit=[{path:prod,old:"old text",next:"new text"},{path:testFile,old:"old",next:"tested"}];
const open=f=>f.district("A","open",{paths:[prod,testFile]});
test("publishes both blobs in one checked fast-forward",async()=>{
  const f=fixture();await open(f);const r=await f.district("A","publish",{message:"feature",edits:edit});
  assert.equal(r.sha,"C");assert.equal(f.calls.filter(x=>x[0]==="update_ref").length,1);
});
test("foreign green cannot unblock pending HEAD",async()=>{
  const f=fixture("queued");await open(f);await assert.rejects(f.district("A","publish",{message:"feature",edits:edit}),/CI/);
  assert.ok(!f.calls.some(x=>x[0]==="create_tree"));
});
test("stale head and ambiguous anchor stop before writes",async()=>{
  const f=fixture();await open(f);
  await assert.rejects(f.district("A","publish",{message:"feature",edits:[{...edit[0],old:"absent"}]}),/Ancla/);
  f.s.tip="other";
  await assert.rejects(f.district("A","publish",{message:"feature",edits:edit}),/Conflicto/);
  assert.ok(!f.calls.some(x=>x[0]==="create_tree"));
});
test("single-blob diff cannot pass as tested implementation",async()=>{
  const f=fixture();await open(f);await assert.rejects(f.district("A","publish",{message:"feature",edits:edit.slice(0,1)}),/prueba/);
});
test("scope prevents cross-lane and workflow writes",async()=>{
  const f=fixture();for(const path of [".github/workflows/phase0.yml","world/district_01/layout.json",root+"../x"])
    await assert.rejects(f.district("A","open",{paths:[path]}),/alcance/);
});
test("no publication success if write requires approval",async()=>{
  const f=fixture("success",{update_ref:()=>{throw Error("approval required")}});
  await open(f);await assert.rejects(f.district("A","publish",{message:"feature",edits:edit}),/approval required/);
  assert.equal(f.s.tip,"H");
});
test("new file uses explicit missing path verified in full tree",async()=>{
  const f=fixture();const path=root+"MechanicOrder.java";
  await f.district("A","open",{paths:[testFile],newPaths:[path]});
  const r=await f.district("A","publish",{message:"feature",edits:[{path,old:null,next:"class MechanicOrder {}"},edit[1]]});
  assert.equal(r.sha,"C");
});

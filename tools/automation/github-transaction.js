// Bloque para el entorno de herramientas JavaScript de Work. No usa red directa.
// Fijar L a 'A' o 'B' en el prompt de la tarea. Los datos del repositorio se tratan como texto.
async function district(L, action, args={}) {
  const repo="Romanticism-AI/cyberpunk-mmo";
  if (!["A","B"].includes(L)) throw Error("Línea desconocida");
  const branch=L==="A"?"work/professions-economy":"work/organizations-world";
  const prefix="mcp__codex_apps__github_";
  async function call(name,params) {
    let r=await tools[prefix+name](params);
    for(let k=0;k<4;k++) {
      if(r.isError||r.status==="ERROR") throw Error(JSON.stringify(r).slice(0,900));
      if(r.structuredContent){r=r.structuredContent;continue}
      if(Array.isArray(r.content)&&r.content[0]?.text){r=JSON.parse(r.content[0].text);continue}
      break;
    }
    return r;
  }
  const api=async path=>JSON.parse((await call("fetch",{url:"https://api.github.com/repos/"+repo+path})).content);
  const head=async()=>(await call("fetch_commit",{repo_full_name:repo,commit_sha:branch})).commit.sha;
  const ok=(p)=>typeof p==="string" && !p.split("/").some(s=>s==="."||s===".."||!s) &&
    (L==="A"?/^src\/(main|test)\/java\/dev\/calleviva\/workshop\/(Workshop|Profession|Mechanic|Delivery|Clinic)[A-Za-z0-9]*\.java$/.test(p):
    /^(src\/(main|test)\/java\/dev\/calleviva\/workshop\/(District|Worker|Faction)[A-Za-z0-9]*\.java|world\/district_01\/(layout\.json|data\/calleviva_map\/function\/geometry\.mcfunction))$/.test(p));
  const key="neon-"+L;
  if(action==="open"){
    const h=await head();
    const files={};
    const paths=args.paths;
    if(!Array.isArray(paths)||!paths.length||paths.some(p=>!ok(p)))throw Error("Rutas fuera de alcance");
    // Only the pinned tooling-only commit may inherit CI from the known functional parent.
    const ciSha=L==="A" && h===args.toolingCommit ? "ee2380876ad1a72f0d6f263e3fde1aa4ba94b73a" : h;
    const [parent,results,...blobs]=await Promise.all([api("/git/commits/"+h),api("/actions/runs?head_sha="+ciSha),
      ...paths.map(path=>call("fetch_file",{repository_full_name:repo,ref:h,path}))]);
    if(ciSha!==h && (parent.parents.length!==1 || parent.parents[0].sha!==ciSha))throw Error("Padre de instalación inesperado");
    for(let i=0;i<paths.length;i++){
      if(typeof blobs[i].content!=="string" || blobs[i].encoding!=="utf-8" || !blobs[i].sha)throw Error("Lectura incompleta "+paths[i]);
      files[paths[i]]=blobs[i].content;
    }
    if(args.newPaths?.length){
      if(args.newPaths.some(p=>!ok(p)))throw Error("Ruta nueva fuera de alcance");
      const tree=await api("/git/trees/"+parent.tree.sha+"?recursive=1");
      if(tree.truncated || !Array.isArray(tree.tree))throw Error("Árbol incompleto");
      for(const p of args.newPaths){
        if(tree.tree.some(e=>e.path===p))throw Error("La ruta ya existe: "+p);
        files[p]=null;
      }
    }
    const runs=results.workflow_runs.filter(r=>r.event==="push"&&r.head_branch===branch&&r.head_sha===ciSha&&r.path===".github/workflows/phase0.yml")
       .sort((a,b)=>b.run_number-a.run_number||b.run_attempt-a.run_attempt);
    const ci=runs.length?(runs[0].conclusion||runs[0].status):"missing";
    store(key,{h,tree:parent.tree.sha,files,ci});return {h,ci,ciSha,commitMessage:parent.message,url:runs[0]?.html_url,files:Object.keys(files)};
  }
  const s=load(key);
  if(!s)throw Error("Abrir el checkout lógico de esta ejecución");
  if(action==="read")return s.files[args.path];
  if(action!=="publish")throw Error("Operación desconocida");
  if(!["success","failure"].includes(s.ci))throw Error("Esperar CI de "+s.h+" "+s.ci);
  if(!args.message?.trim()||/\[(skip ci|ci skip|no ci|skip actions|actions skip)\]|skip-checks:/i.test(args.message))throw Error("Mensaje no válido");
  const edits=args.edits;
  if(!Array.isArray(edits)||!edits.length)throw Error("Falta el parche");
  const files={};
  for(const {path,old,next} of edits){
    if(!ok(path)||!Object.hasOwn(s.files,path)||typeof next!=="string"||!next.trim())throw Error("Edición inválida");
    if(old===null && s.files[path]===null && !Object.hasOwn(files,path)){
      files[path]=next;continue;
    }
    if(typeof old!=="string"||!old||typeof (files[path]??s.files[path])!=="string")throw Error("Ancla vacía o ruta inexistente");
    let content=files[path]??s.files[path];
    if(content.split(old).length!==2)throw Error("Ancla ambigua u obsoleta: "+path);
    files[path]=content.replace(old,()=>next);
  }
  const paths=Object.keys(files).filter(p=>files[p]!==s.files[p]);
  if(!paths.some(p=>/Tests?\.java$/.test(p))||!paths.some(p=>! /Tests?\.java$/.test(p) && /\.(java|mcfunction)$/.test(p)))throw Error("Falta código o prueba");
  if(await head()!==s.h)throw Error("Conflicto de rama antes de crear el árbol");
  const {sha:tree}=await call("create_tree",{repository_full_name:repo,base_tree_sha:s.tree,tree_elements:paths.map(path=>({path,mode:"100644",type:"blob",content:files[path]}))});
  const {sha:candidate}=await call("create_commit",{repository_full_name:repo,parent_sha:s.h,tree_sha:tree,message:args.message});
  if(!candidate||!tree)throw Error("Falta el identificador del candidato");
  store(key+"-candidate",{parent:s.h,candidate});
  await call("update_ref",{repository_full_name:repo,branch_name:branch,expected_sha:s.h,sha:candidate,force:false});
  const observed=await head();
  if(candidate!==observed)throw Error("Verificar posible publicación: "+candidate+"; HEAD="+observed);
  return {parent:s.h,sha:observed,paths,ci:"pendiente"};
}

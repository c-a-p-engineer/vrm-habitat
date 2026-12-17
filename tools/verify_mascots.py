#!/usr/bin/env python3
"""Verify packaged VRM structure and bounds relied on by Android VrmGeometry."""
import json
import math
from pathlib import Path
import struct

BASE=Path(__file__).resolve().parents[1]/"app/src/main/assets/mascots"
def get(buf,k,fmt="I"):return struct.unpack_from("<"+fmt,buf,k)[0]
for path in sorted(BASE.glob("*.vrm")):
    raw=path.read_bytes()
    assert raw[:4]==b"glTF" and get(raw,4)==2 and get(raw,8)==len(raw)<2*1024*1024
    jl=get(raw,12);assert get(raw,16)==0x4e4f534a and jl%4==0
    bin_off=28+jl;assert get(raw,jl+24)==0x004e4942 and get(raw,jl+20)==len(raw)-bin_off
    root=json.loads(raw[20:20+jl])
    assert "VRMC_vrm" in root["extensionsUsed"]
    vrm=root["extensions"]["VRMC_vrm"];assert vrm["specVersion"]=="1.0"
    assert len(vrm["humanoid"]["humanBones"])==21
    nodes=root["nodes"];skin=root["skins"][0];joints=skin["joints"]
    seen=set()
    def visit(i):
        assert 0<=i<len(nodes) and i not in seen
        seen.add(i)
        for k in nodes[i].get("children",[]):visit(k)
    for n in root["scenes"][0]["nodes"]:visit(n)
    assert seen==set(range(len(nodes)))
    bones=vrm["humanoid"]["humanBones"]
    assert len({b["node"] for b in bones.values()})==len(bones)
    assert {b["node"] for b in bones.values()}<=set(joints)
    for n in ("hips","spine","head","leftHand","rightHand","leftFoot","rightFoot"):
        assert n in bones
    def accessor(i,t):
        a=root["accessors"][i];v=root["bufferViews"][a["bufferView"]]
        assert a["type"]==t and v["buffer"]==0 and v["byteOffset"]%4==0 and "uri" not in root["buffers"][0]
        fmt={5121:"B",5123:"H",5126:"f"}[a["componentType"]]
        width={"SCALAR":1,"VEC3":3,"VEC4":4,"MAT4":16}[t];n=a["count"]*width
        assert n*struct.calcsize("<"+fmt)<=v["byteLength"]
        vals=struct.unpack_from("<"+str(n)+fmt,raw,bin_off+v["byteOffset"])
        assert all(math.isfinite(x) for x in vals)
        return a,vals
    _,inverse=accessor(skin["inverseBindMatrices"],"MAT4");assert len(inverse)==16*len(joints)
    tri=0; bone_uses=set(); xyz=[]
    mesh_node=next(x for x in nodes if "mesh" in x)
    assert mesh_node["skin"]==0
    for p in root["meshes"][mesh_node["mesh"]]["primitives"]:
        a=p["attributes"]
        pos,px=accessor(a["POSITION"],"VEC3");norm,normals=accessor(a["NORMAL"],"VEC3")
        _,ii=accessor(p["indices"],"SCALAR");j,jj=accessor(a["JOINTS_0"],"VEC4");w,ww=accessor(a["WEIGHTS_0"],"VEC4")
        assert pos["count"]==norm["count"]==j["count"]==w["count"]
        assert min(ii)>=0 and max(ii)<pos["count"] and len(ii)%3==0
        assert max(jj)<len(joints) and w["normalized"] and set(ww[::4])=={255}
        assert all(abs(sum(v*v for v in normals[k:k+3])-1)<.001 for k in range(0,len(normals),3))
        assert all(abs(px[k])<3 for k in range(len(px)))
        assert 0<=p["material"]<len(root["materials"])
        tri+=len(ii)//3
        bone_uses.update(jj[::4])
        xyz.extend(zip(px[0::3],px[1::3],px[2::3]))
    assert 100<tri<20000
    assert abs(min(p[1] for p in xyz)) < .005
    assert max(p[1] for p in xyz) > 1.
    if path.stem=="slime":
        assert bone_uses=={bones["spine"]["node"]}, "slime must have no separate limb geometry"
        assert max(abs(p[0]) for p in xyz if p[1]<.2) > .42, "continuous gel base"
    else:
        assert len(bone_uses)>=6
    print(f"{path.name}: {len(raw):,} bytes, {tri:,} triangles, {len(bone_uses)} weighted joints")
assert [p.name for p in sorted(BASE.glob("*.vrm"))]==["cat.vrm","rabbit.vrm","slime.vrm"]

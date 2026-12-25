#!/usr/bin/env python3
"""Actual document picker sorting against synthetic file metadata only.

The old comparators are retained as references for stable-order/probe parity.
No java.io.File or user filesystem is accessed by the Java fixture.
"""
from pathlib import Path
import subprocess
import tempfile
import sys

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
source = (root / "TMessagesProj/src/main/java/org/telegram/ui/Components/ChatAttachAlertDocumentLayout.java").read_text()


def method(sig):
    a = source.index(sig)
    b = source.index("{", a) + 1
    d = 1
    while d:
        d += (source[b] == "{") - (source[b] == "}")
        b += 1
    return source[a:b]


actual = "\n".join(method(sig) for sig in ("private void sortRecentItems()", "private void sortFileItems()"))
fixture = r"""
import java.util.*;
class DocumentSortFixture {
    static class File {
        final String name,path;
        boolean directory;
        long modified;
        boolean dynamic;
        int dirReads,modifiedReads,nameReads;
        File(String name,String path,boolean directory,long modified){
            this.name=name;this.path=path;this.directory=directory;this.modified=modified;
        }
        boolean isDirectory(){dirReads++;return dynamic&&dirReads>1?!directory:directory;}
        long lastModified(){modifiedReads++;return dynamic&&modifiedReads>1?modified+modifiedReads*1000:modified;}
        String getName(){nameReads++;return name;}
        void resetReads(){dirReads=modifiedReads=nameReads=0;}
        @Override public boolean equals(Object o){return o instanceof File&&path.equals(((File)o).path);}
        @Override public int hashCode(){return path.hashCode();}
    }
    static class ListItem { final File file; ListItem(File file){this.file=file;} }
    static class ListAdapter {
        ArrayList<ListItem> recentItems=new ArrayList<>(),items=new ArrayList<>();
    }
    final ListAdapter listAdapter=new ListAdapter();
    File currentDir=new File("folder","root",true,0);
    boolean sortByName;
    static int checks;
    static void require(boolean condition,String detail){
        checks++;if(!condition)throw new AssertionError(detail);
    }
    // Verbatim pre-optimization comparator behavior.
    void oldSortRecentItems(){
        Collections.sort(listAdapter.recentItems, (o1,o2)->{
            if(sortByName){
                String lm=o1.file.getName();
                String rm=o2.file.getName();
                return lm.compareToIgnoreCase(rm);
            }else{
                long lm=o1.file.lastModified();
                long rm=o2.file.lastModified();
                if(lm==rm)return 0;
                else if(lm>rm)return -1;
                else return 1;
            }
        });
    }
    void oldSortFileItems(){
        if(currentDir==null)return;
        Collections.sort(listAdapter.items, (lhs,rhs)->{
            if(lhs.file==null)return -1;
            else if(rhs.file==null)return 1;
            boolean isDir1=lhs.file.isDirectory();
            boolean isDir2=rhs.file.isDirectory();
            if(isDir1!=isDir2)return isDir1?-1:1;
            else if(isDir1||sortByName)return lhs.file.getName().compareToIgnoreCase(rhs.file.getName());
            else{
                long lm=lhs.file.lastModified();
                long rm=rhs.file.lastModified();
                if(lm==rm)return 0;
                else if(lm>rm)return -1;
                else return 1;
            }
        });
    }
    static ListItem row(String name,String path,boolean dir,long modified){
        return new ListItem(new File(name,path,dir,modified));
    }
    static void same(ArrayList<ListItem> a,ArrayList<ListItem> b,String detail){
        require(a.size()==b.size(),detail+" size");
        for(int i=0;i<a.size();i++)require(a.get(i)==b.get(i),detail+" identity "+i);
    }
    static long[] parity(ArrayList<ListItem> input,boolean recent, boolean byName, boolean log){
        var p=new DocumentSortFixture();p.sortByName=byName;
        if(recent)p.listAdapter.recentItems=new ArrayList<>(input);
        else p.listAdapter.items=new ArrayList<>(input);
        Set<File> files=Collections.newSetFromMap(new IdentityHashMap<>());
        for(var row:input)if(row.file!=null){files.add(row.file);row.file.resetReads();row.file.dynamic=false;}
        if(recent)p.oldSortRecentItems();else p.oldSortFileItems();
        ArrayList<ListItem> old=recent?p.listAdapter.recentItems:p.listAdapter.items;
        IdentityHashMap<File,int[]> oldCounts=new IdentityHashMap<>();
        long oldDirs=0,oldDates=0;
        for(var f:files){
            oldCounts.put(f,new int[]{f.dirReads,f.modifiedReads,f.nameReads});
            oldDirs+=f.dirReads;oldDates+=f.modifiedReads;
            f.resetReads();
        }
        if(recent)p.listAdapter.recentItems=new ArrayList<>(input);
        else p.listAdapter.items=new ArrayList<>(input);
        if(recent)p.sortRecentItems();else p.sortFileItems();
        ArrayList<ListItem> next=recent?p.listAdapter.recentItems:p.listAdapter.items;
        same(next,old,"exact stable original order");
        long newDirs=0,newDates=0;
        for(var f:files){
            int[] probes=oldCounts.get(f);
            require(f.dirReads<=1&&f.modifiedReads<=1,"metadata at most once per queried object");
            require((f.dirReads>0)==(probes[0]>0),"no extra directory query on previously unqueried object");
            require((f.modifiedReads>0)==(probes[1]>0),"no extra modified query on previously unqueried object");
            require(f.nameReads==probes[2],"same name comparison calls");
            if(byName)require(f.modifiedReads==0,"name mode never asks mtime");
            if(recent)require(f.dirReads==0,"recent never asks directory");
            else if(f.directory)require(f.modifiedReads==0,"directory sorted by name, no mtime");
            newDirs+=f.dirReads;newDates+=f.modifiedReads;
        }
        if(log)System.out.println(input.size()+" rows "+(recent?"recent":"directory")+" "+(byName?"name":"date")+": isDirectory "+oldDirs+"→"+newDirs+", lastModified "+oldDates+"→"+newDates);
        return new long[]{oldDirs,oldDates,newDirs,newDates};
    }
    static void dynamic(ArrayList<ListItem> input,boolean recent){
        var p=new DocumentSortFixture();p.sortByName=false;
        if(recent)p.listAdapter.recentItems=new ArrayList<>(input);
        else p.listAdapter.items=new ArrayList<>(input);
        for(var r:input)if(r.file!=null){r.file.dynamic=false;r.file.resetReads();}
        if(recent)p.oldSortRecentItems();else p.oldSortFileItems();
        ArrayList<ListItem> expected=recent?p.listAdapter.recentItems:p.listAdapter.items;
        for(var r:input)if(r.file!=null){r.file.dynamic=true;r.file.resetReads();}
        if(recent)p.listAdapter.recentItems=new ArrayList<>(input);
        else p.listAdapter.items=new ArrayList<>(input);
        if(recent)p.sortRecentItems();else p.sortFileItems();
        same(recent?p.listAdapter.recentItems:p.listAdapter.items,expected,"coherent first metadata snapshot within sort");
        for(var r:input)if(r.file!=null){
            require(r.file.modifiedReads<=1&&r.file.dirReads<=1,"no changing second metadata read");
            // New metadata must be observed by a later sort, not retained persistently.
            r.file.dynamic=false;r.file.directory=!r.file.directory;r.file.modified=-r.file.modified;r.file.resetReads();
        }
        if(recent)p.listAdapter.recentItems=new ArrayList<>(input);
        else p.listAdapter.items=new ArrayList<>(input);
        if(recent)p.oldSortRecentItems();else p.oldSortFileItems();
        expected=recent?p.listAdapter.recentItems:p.listAdapter.items;
        for(var r:input)if(r.file!=null)r.file.resetReads();
        if(recent)p.listAdapter.recentItems=new ArrayList<>(input);
        else p.listAdapter.items=new ArrayList<>(input);
        if(recent)p.sortRecentItems();else p.sortFileItems();
        same(recent?p.listAdapter.recentItems:p.listAdapter.items,expected,"fresh metadata on next sort");
    }
    public static void main(String[] args){
        ArrayList<ListItem> input=new ArrayList<>();
        Random random=new Random(19275);
        for(int i=0;i<1500;i++){
            input.add(row("f"+random.nextInt(120),"path"+i,i%7==0,random.nextInt(80)));
        }
        for(boolean byName:new boolean[]{false,true})for(boolean recent:new boolean[]{false,true}){
            var rows=new ArrayList<>(input);
            if(!recent)rows.add(0,new ListItem(null));
            long[] probes=parity(rows,recent,byName,true);
            if(!recent)require(probes[0]>probes[2],"large file sort directory reductions");
            if(!byName)require(probes[1]>probes[3],"large date sort mtime reductions");
        }
        // One null parent, both directories and files, case and date ties, same File reference, equal path/different identity.
        var alias=new File("SAME","same-path",false,3);
        ArrayList<ListItem> mixed=new ArrayList<>(List.of(
            new ListItem(null),row("b","d2",true,55), row("a","d1",true,20),
            row("same","same-path",false,15),new ListItem(alias),new ListItem(alias),
            row("z","z",false,15),row("A","a",false,15),row("a","a2",false,15)));
        for(boolean byName:new boolean[]{false,true}){
            parity(mixed,false,byName,false);
            parity(new ArrayList<>(mixed.subList(1,mixed.size())),true,byName,false);
            parity(new ArrayList<>(),false,byName,false);
            parity(new ArrayList<>(),true,byName,false);
            parity(new ArrayList<>(List.of(new ListItem(null))),false,byName,false);
            parity(new ArrayList<>(List.of(row("one","one",false,7))),false,byName,false);
            parity(new ArrayList<>(List.of(row("one","one",false,7))),true,byName,false);
            parity(new ArrayList<>(List.of(new ListItem(null),row("one","one",false,7),row("dir","dir",true,2))),false,byName,false);
        }
        for(int n=2;n<64;n++){
            var rows=new ArrayList<ListItem>();
            for(int i=0;i<n;i++)rows.add(row("R"+random.nextInt(8),"r"+i,random.nextBoolean(),random.nextInt(3)));
            for(boolean byName:new boolean[]{false,true}){
                parity(new ArrayList<>(rows),true,byName,false);
                var files=new ArrayList<>(rows);files.add(random.nextInt(files.size()),new ListItem(null));
                parity(files,false,byName,false);
            }
        }
        var dynamicRows=new ArrayList<ListItem>();
        for(int i=0;i<100;i++)dynamicRows.add(row("r"+(100-i),"dynamic"+i,i%4==0,1000-i*7));
        dynamic(dynamicRows,true);
        dynamicRows.add(0,new ListItem(null));dynamic(dynamicRows,false);
        var p=new DocumentSortFixture();p.currentDir=null;p.listAdapter.items=new ArrayList<>(input);
        for(var row:input)row.file.resetReads();
        p.sortFileItems();same(p.listAdapter.items,input,"root sort guard");
        for(var row:input)require(row.file.dirReads==0&&row.file.modifiedReads==0,"root no metadata read");
        System.out.println("Document sort metadata: "+checks+" assertions passed");
    }
"""
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp, "DocumentSortFixture.java")
    java.write_text(fixture + actual + "\n}\n")
    subprocess.run(["java", str(java)], check=True)

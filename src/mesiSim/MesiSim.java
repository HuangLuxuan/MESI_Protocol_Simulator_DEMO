package mesiSim;

import java.io.File;
import java.io.IOException;

public class MesiSim {
    public static void main(String[] args) {
        try {
            Core core0 = new Core(new File("trace0.txt"));
            Core core1 = new Core(new File("trace1.txt"));
            Cache cache0 = new Cache(0, 8, 8, 64);
            Cache cache1 = new Cache(1, 8, 8, 64);
            int clk = 0;
            while (!core0.hlt() || !core1.hlt()) {
                System.out.printf("\n========\ntick %d: core0: ", clk++);
                Operation op = core0.tick();
                System.out.println(op);
                if (!op.nop) {
                    Cache.Item itm = cache0.findItem(op.address);
                    if (itm.lruWriteBackRequired) {
                        System.out.println("Miss!!!!");
                        if (itm.state == Cache.CacheState.M) {
                            int oldAddress = (itm.tag * cache0.set + itm.s) * cache0.lineBytes;
                            System.out.printf("Cache %d: Write %08x to memory\n", cache0.idx, oldAddress);
                            // 其余核心必然处于I状态或者tag不匹配，不需要调用onRemoteWrite了
                            // cache1.onRemoteWrite(oldAddress);
                        }
                        itm.tag = itm.lruNewTag;
                        itm.lruWriteBackRequired = false;
                        itm.state = Cache.CacheState.I;
                    } else if (itm.state == Cache.CacheState.I)
                        System.out.println("Miss!!!!");
                    System.out.printf("Set %x, Way %x is assigned to %08X\n", //
                            itm.s, itm.w, (itm.tag * cache0.set + itm.s) * cache0.lineBytes);
                    if (op.nRW) {
                        cache1.onRemoteWrite(op.address);
                        cache0.onLocalWrite(op.address);
                    } else {
                        cache1.onRemoteRead(op.address);
                        cache0.onLocalRead(op.address);
                    }
                    cache0.setUsed(itm.s, itm.w);
                }
                System.out.printf("\n========\ntick %d: core1: ", clk++);
                op = core1.tick();
                System.out.println(op);
                if (!op.nop) {
                    Cache.Item itm = cache1.findItem(op.address);
                    if (itm.lruWriteBackRequired) {
                        System.out.println("Miss!!!!");
                        if (itm.state == Cache.CacheState.M) {
                            int oldAddress = (itm.tag * cache1.set + itm.s) * cache1.lineBytes;
                            System.out.printf("Cache %d: Write %08x to memory\n", cache1.idx, oldAddress);
                            // 其余核心必然处于I状态或者tag不匹配，不需要调用onRemoteWrite了
                            // cache0.onRemoteWrite(oldAddress);
                        }
                        itm.tag = itm.lruNewTag;
                        itm.lruWriteBackRequired = false;
                        itm.state = Cache.CacheState.I;
                    } else if (itm.state == Cache.CacheState.I)
                        System.out.println("Miss!!!!");
                    System.out.printf("Set %x, Way %x is assigned to %08X\n", //
                            itm.s, itm.w, (itm.tag * cache1.set + itm.s) * cache1.lineBytes);
                    if (op.nRW) {
                        cache0.onRemoteWrite(op.address);
                        cache1.onLocalWrite(op.address);
                    } else {
                        cache0.onRemoteRead(op.address);
                        cache1.onLocalRead(op.address);
                    }
                    cache1.setUsed(itm.s, itm.w);
                }
            }
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }
}

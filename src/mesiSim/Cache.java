package mesiSim;

public class Cache {
    final int way;
    final int set;
    final int lineBytes;
    final Item items[][];
    final boolean lru[][];
    final int idx;

    public Cache(int idx, int way, int set, int lineBytes) {
        this.idx = idx;
        this.way = way;
        this.set = set;
        this.lineBytes = lineBytes;
        items = new Item[set][way];
        for (int i = 0; i < set; i++)
            for (int j = 0; j < way; j++)
                items[i][j] = new Item(i, j);
        if (way > 1) {
            lru = new boolean[set][way * (way - 1) / 2];// way * way上三角
        } else
            lru = null;
    }

    public boolean readLRU(int s, int i, int j) {
        if (i >= way)
            throw new IllegalArgumentException("invalid: i>=way: " + i + "," + way);
        if (j >= way)
            throw new IllegalArgumentException("invalid: j>=way: " + j + "," + way);
        if (i == j)
            throw new IllegalArgumentException("invalid: i==j: " + i);
        boolean cmp = i > j;
        if (cmp) {
            int t = i;
            i = j;
            j = t;
        }
        int offset = (way - 1 + way - i) * i / 2;
        return cmp ^ (lru[s][offset + j]);
    }

    public void writeLRU(int s, int i, int j, boolean old) {
        if (i >= way)
            throw new IllegalArgumentException("invalid: i>=way: " + i + "," + way);
        if (j >= way)
            throw new IllegalArgumentException("invalid: j>=way: " + j + "," + way);
        if (i == j)
            throw new IllegalArgumentException("invalid: i==j: " + i);
        boolean cmp = i > j;
        if (cmp) {
            int t = i;
            i = j;
            j = t;
        }
        int offset = (way - 1 + way - i) * i / 2;
        lru[s][offset + j - i - 1] = old ^ cmp;
    }

    public void setUsed(int s, int w) {
        for (int j = 0; j < way; j++) {
            if (w == j)
                continue;
            writeLRU(s, w, j, false);
        }
    }

    public boolean isLRU(Item i) {
        for (int j = 0; j < way; j++) {
            if (j == i.w)
                continue;
            if (!readLRU(i.s, i.w, j))
                return false;
        }
        return true;
    }

    public Item findItem(int address) {
        address /= lineBytes;
        int s = address % set;
        address /= set;
        Item lruItem = null;
        Item invalidItem = null;
        for (Item itm : items[s]) {
            if (invalidItem == null && isLRU(itm))
                lruItem = itm;
            if (itm.state == CacheState.I) {
                if (invalidItem == null)
                    invalidItem = itm;
                continue;
            }
            if (itm.tag == address)
                return itm;
        }
        if (invalidItem != null) {
            invalidItem.tag = address;
            return invalidItem;
        }
        if (lruItem == null)
            throw new IllegalStateException("Least recent used item not found");
        System.out.printf("Cache %d: Invalidating Cache Line: Set %x, Way %x: from %08X(%s) to %08X\n", //
                idx, s, lruItem.w, (lruItem.tag * set + s) * lineBytes, //
                lruItem.state == null ? "X" : lruItem.state.name(), (address * set + s) * lineBytes);
        lruItem.lruNewTag = address;
        lruItem.lruWriteBackRequired = true;
        return lruItem;
    }

    public void onRemoteWrite(int address) {
        address /= lineBytes;
        int s = address % set;
        address /= set;
        for (Item itm : items[s]) {
            if (itm.tag != address)
                continue;
            switch (itm.state) {
                case I:
                    break;
                case M:
                    System.out.printf("Cache %d: Write %08x to memory\n", //
                            idx, (address * set + s) * lineBytes);
                case S:
                case E:
                    System.out.printf("Cache %d: Set %x, Way %x (%08X): %s -> I\n", //
                            idx, s, itm.w, (address * set + s) * lineBytes, itm.state.name());
                    itm.state = CacheState.I;
                    break;
            }
        }
    }

    public void onRemoteRead(int address) {
        address /= lineBytes;
        int s = address % set;
        address /= set;
        for (Item itm : items[s]) {
            if (itm.tag != address)
                continue;
            switch (itm.state) {
                case I:
                case S:
                    break;
                case M:
                    System.out.printf("Cache %d: Write %08x to memory\n", //
                            idx, (address * set + s) * lineBytes);
                case E:
                    System.out.printf("Cache %d: Set %x, Way %x (%08X): %s -> S\n", //
                            idx, s, itm.w, (address * set + s) * lineBytes, itm.state.name());
                    itm.state = CacheState.S;
                    break;
            }
        }
    }

    public void onLocalRead(int address) {
        address /= lineBytes;
        int s = address % set;
        address /= set;
        for (Item itm : items[s]) {
            if (itm.tag != address)
                continue;
            switch (itm.state) {
                case I:
                    System.out.printf("Cache %d: Read %08x from bus\n", //
                            idx, (address * set + s) * lineBytes);
                    System.out.printf("Cache %d: Set %x, Way %x (%08X): I -> S\n", //
                            idx, s, itm.w, (address * set + s) * lineBytes);
                    itm.state = CacheState.S;
                    break;
                case S:
                case E:
                case M:
                    break;
            }
        }
    }

    public void onLocalWrite(int address) {
        address /= lineBytes;
        int s = address % set;
        address /= set;
        for (Item itm : items[s]) {
            if (itm.tag != address)
                continue;
            switch (itm.state) {
                case I:
                    System.out.printf("Cache %d: Read %08x from bus\n", //
                            idx, (address * set + s) * lineBytes);
                case S:
                    System.out.printf("Cache %d: Write %08x to memory\n", //
                            idx, (address * set + s) * lineBytes);
                    System.out.printf("Cache %d: Set %x, Way %x (%08X): %s -> E\n", //
                            idx, s, itm.w, (address * set + s) * lineBytes, itm.state.name());
                    itm.state = CacheState.E;
                    break;
                case E:
                    System.out.printf("Cache %d: Set %x, Way %x (%08X): E -> M\n", //
                            idx, s, itm.w, (address * set + s) * lineBytes);
                case M:
                    itm.state = CacheState.M;
                    break;
            }
        }
    }

    public static class Item {
        public CacheState state;
        public int tag;
        public final int s, w;

        // 仅用于findItem函数的返回值，标记需要回收的Cache Line
        public boolean lruWriteBackRequired = false;
        public int lruNewTag;

        public Item(int s, int w) {
            this.s = s;
            this.w = w;
            state = CacheState.I;
        }
    }

    public static enum CacheState {
        I, S, E, M;
    }
}

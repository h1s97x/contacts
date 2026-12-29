package com.zenkit.contacts.domain.index

/**
 * GB2312 一级汉字（3755 字）的无声调全拼表。
 *
 * 数据来源：GB2312 一级字库按拼音排序，表中记录 475 段连续同音区间（每项 `音节:字数`），
 * 运行时按汉字的 GBK 编码换算下标查表，不依赖网络与系统拼音库。
 * 多音字在此只保留最常用的读音，人名常见异读见 [Pinyin] 中的多音字补充表。
 */
internal object PinyinTable {

    const val LEVEL1_COUNT = 3755

    private val RUNS_DATA = """
a:2,ai:13,an:9,ang:3,ao:9,ba:18,bai:8,ban:15,bang:12,bao:4,bo:1,bao:12,bei:15,ben:4,beng:6,bi:19,pi:1,bi:4,
bian:12,biao:4,bie:4,bin:6,bing:9,bo:17,po:1,bo:1,bu:1,bo:1,bu:9,ca:1,cai:11,can:7,cang:5,cao:5,ce:5,ceng:2,
cha:11,chai:3,chan:1,can:1,chan:8,chang:5,zhang:1,chang:7,chao:9,che:6,chen:10,cheng:15,chi:3,shi:1,chi:12,
chong:5,chou:12,chu:16,chuai:1,chuan:7,chuang:6,chui:5,chun:7,chuo:2,ci:12,cong:6,cou:1,cu:4,cuan:3,cui:8,cun:3,
cuo:6,da:6,dai:12,dan:15,dang:5,dao:12,de:3,deng:7,di:19,dian:16,diao:9,die:7,ding:9,diu:1,dong:10,dou:8,du:14,
duan:6,dui:4,dun:9,duo:12,e:13,en:1,er:8,fa:8,fan:17,fang:11,fei:12,fen:15,feng:15,fu:1,fou:1,fu:24,pu:1,fu:20,
ga:2,gai:6,gan:11,gang:9,gao:10,ge:11,ha:1,ge:5,gei:1,gen:2,geng:7,gong:15,gou:9,gu:18,gua:6,guai:3,guan:11,
guang:3,gui:16,gun:3,guo:6,ha:1,hai:7,han:19,hang:3,hao:9,he:10,hao:1,he:7,hei:2,hen:4,heng:5,hong:9,hou:7,hu:18,
hua:9,huai:5,huan:3,hai:1,huan:10,huang:14,hui:21,hun:6,huo:10,ji:53,jia:17,jian:24,kan:1,jian:15,jiang:13,
jiao:10,jue:1,jiao:17,jie:9,ju:1,jie:9,ji:1,jie:7,jin:20,jing:25,jiong:2,jiu:17,ju:25,juan:7,jue:10,jun:11,ka:3,
ge:1,kai:5,kan:6,kang:7,kao:4,ke:15,ken:4,keng:2,kong:4,kou:4,ku:7,kua:5,kuai:4,kuan:2,kuang:8,kui:7,gui:1,kui:3,
kun:4,kuo:4,la:7,lai:3,lan:15,lang:7,lao:9,lei:1,le:1,lei:8,le:1,lei:2,leng:3,li:34,lia:1,lian:14,liang:11,
liao:7,lao:1,le:1,liao:4,lie:5,lin:12,ling:14,liu:11,long:9,lou:6,lu:20,lv:14,luan:6,lve:2,lun:7,luo:12,ma:9,
mai:6,man:9,mang:6,mao:12,me:1,mei:16,men:3,meng:8,mi:14,mian:9,miao:8,mie:2,min:6,ming:6,miu:1,mo:17,mou:3,
mu:15,na:7,nai:5,nan:3,nang:1,nao:5,ne:1,nei:2,nen:1,neng:1,ni:11,nian:7,niang:2,niao:2,nie:7,nin:1,ning:6,niu:4,
nong:4,nu:3,nv:1,nuan:1,nve:2,nuo:4,o:1,ou:7,pa:6,pai:6,pan:8,pang:5,pao:7,pei:9,pen:2,peng:14,pi:17,pian:4,
piao:4,pie:2,pin:5,ping:9,po:8,pou:1,pu:15,qi:36,qia:3,qian:22,qiang:8,qiao:15,qie:1,jia:1,qie:3,qin:11,qing:13,
qiong:2,qiu:8,qu:13,quan:11,que:1,gui:1,que:6,qun:2,ran:4,rang:5,rao:3,re:2,ren:10,reng:2,ri:1,rong:10,rou:3,
ru:10,ruan:2,rui:3,run:2,ruo:2,sa:3,sai:4,san:4,sang:3,sao:4,se:3,sen:1,seng:1,sha:9,shai:2,shan:16,shang:8,
shao:11,she:12,shen:16,sheng:11,shi:12,shen:1,shi:34,shou:10,shu:33,shua:2,shuai:4,shuan:2,shuang:3,shui:4,
shun:4,shuo:4,si:12,ci:1,shi:1,si:2,song:8,sou:4,su:12,suan:3,sui:11,sun:3,suo:8,ta:9,tai:9,tan:18,tang:13,
tao:11,te:1,teng:4,ti:15,tian:8,tiao:5,tie:3,ting:10,tong:13,tou:4,tu:11,tuan:2,tui:6,tun:3,tuo:11,wa:7,wai:2,
wan:17,wang:10,wei:33,wen:10,weng:3,wo:9,wu:29,xi:35,xia:10,sha:1,xia:2,xian:26,xiang:20,xiao:3,xue:1,xiao:14,
xie:21,xin:10,xing:15,xiong:7,xiu:9,xu:13,chu:1,xu:5,xuan:10,xue:6,xun:14,ya:16,yan:33,yang:17,yao:15,ye:15,
yi:53,yin:16,ying:18,yo:1,yong:15,you:20,yu:29,xu:1,yu:15,yuan:20,yue:4,yao:1,yue:5,yun:12,za:3,zai:7,zan:4,
zang:3,zao:14,ze:4,zei:1,zen:1,zeng:2,ceng:1,zeng:1,zha:4,ya:1,zha:5,za:1,zha:3,zhai:6,zhan:7,nian:1,zhan:9,
zhang:15,zhao:10,zhe:10,zhen:16,zheng:11,zhen:1,zheng:3,zhi:43,zhong:11,zhou:14,zhu:26,zhua:1,zhao:1,zhuai:1,
zhuan:6,zhuang:7,chui:1,zhui:5,zhun:2,zhuo:4,zuo:1,zhuo:3,zhe:1,zhuo:2,zi:8,zai:1,zi:6,zong:7,zou:4,zu:8,zuan:2,
zui:4,zun:2,zuo:3,zha:1,zuo:4
"""

    private val runNames: Array<String>
    private val runEnds: IntArray

    init {
        val entries = RUNS_DATA.replace("\n", "").split(',')
        runNames = Array(entries.size) { entries[it].substringBefore(':') }
        runEnds = IntArray(entries.size)
        var total = 0
        entries.forEachIndexed { index, entry ->
            total += entry.substringAfter(':').toInt()
            runEnds[index] = total
        }
        require(total == LEVEL1_COUNT) { "GB2312 一级字库拼音表长度不符：$total" }
    }

    /** 按 GB2312 一级字库下标（0 起）取无声调音节；越界返回 null。 */
    fun syllableAt(index: Int): String? {
        if (index !in 0 until LEVEL1_COUNT) return null
        var low = 0
        var high = runEnds.size - 1
        while (low < high) {
            val mid = (low + high) ushr 1
            if (index < runEnds[mid]) high = mid else low = mid + 1
        }
        return runNames[low]
    }

    /** 按 GBK 编码把汉字映射到一级字库下标；非一级字库汉字返回 -1。 */
    fun level1Index(code: Int): Int {
        val hi = code ushr 8
        val lo = code and 0xFF
        if (hi < 0xB0 || hi > 0xD7 || lo < 0xA1 || lo > 0xFE) return -1
        return (hi - 0xB0) * 94 + (lo - 0xA1)
    }
}

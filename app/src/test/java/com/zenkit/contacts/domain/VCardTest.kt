package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.model.AddressType
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactAddress
import com.zenkit.contacts.domain.model.ContactDate
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactIm
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactRelation
import com.zenkit.contacts.domain.model.ContactWebsite
import com.zenkit.contacts.domain.model.EmailType
import com.zenkit.contacts.domain.model.ImType
import com.zenkit.contacts.domain.model.PhoneType
import com.zenkit.contacts.domain.model.RelationType
import com.zenkit.contacts.domain.model.WebsiteType
import com.zenkit.contacts.domain.vcard.VCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VCardTest {

    private val full = Contact(
        id = 1,
        name = "张三",
        company = "极光科技",
        jobTitle = "产品经理",
        phones = listOf(
            ContactPhone("13800138000", PhoneType.MOBILE),
            ContactPhone("010-12345678", PhoneType.WORK),
        ),
        emails = listOf(ContactEmail("zhangsan@example.com", EmailType.WORK)),
        addresses = listOf(ContactAddress("北京市朝阳区望京街 10 号", AddressType.HOME)),
        birthday = ContactDate(1990, 5, 1),
        anniversary = ContactDate(null, 10, 1),
        note = "大学同学，喜欢爬山",
    )

    @Test
    fun writeContactProducesVCard30WithCrlf() {
        val text = VCard.write(full)
        assertTrue(text.startsWith("BEGIN:VCARD\r\nVERSION:3.0\r\n"))
        assertTrue(text.endsWith("END:VCARD\r\n"))
        assertTrue(text.contains("FN:张三\r\n"))
        assertTrue(text.contains("ORG:极光科技\r\n"))
        assertTrue(text.contains("TITLE:产品经理\r\n"))
        assertTrue(text.contains("TEL;TYPE=CELL:13800138000\r\n"))
        assertTrue(text.contains("TEL;TYPE=WORK:010-12345678\r\n"))
        assertTrue(text.contains("EMAIL;TYPE=WORK:zhangsan@example.com\r\n"))
        assertTrue(text.contains("ADR;TYPE=HOME:;;北京市朝阳区望京街 10 号;;;;\r\n"))
        assertTrue(text.contains("BDAY:1990-05-01\r\n"))
        assertTrue(text.contains("X-ANNIVERSARY:--10-01\r\n"))
        assertTrue(text.contains("NOTE:大学同学，喜欢爬山\r\n"))
    }

    @Test
    fun roundTripPreservesFieldsAndTypes() {
        val parsed = VCard.parse(VCard.write(full))
        assertEquals(1, parsed.size)
        val draft = parsed.single()
        assertEquals("张三", draft.name)
        assertEquals("极光科技", draft.company)
        assertEquals("产品经理", draft.jobTitle)
        assertEquals(full.phones, draft.phones)
        assertEquals(full.emails, draft.emails)
        assertEquals(full.addresses, draft.addresses)
        assertEquals(full.birthday, draft.birthday)
        assertEquals(full.anniversary, draft.anniversary)
        assertEquals(full.note, draft.note)
    }

    @Test
    fun writeAllOutputsMultipleCards() {
        val other = Contact(id = 2, name = "李四", phones = listOf(ContactPhone("13900139000")))
        val text = VCard.writeAll(listOf(full, other))
        assertEquals(2, Regex("BEGIN:VCARD").findAll(text).count())
        val parsed = VCard.parse(text)
        assertEquals(listOf("张三", "李四"), parsed.map { it.name })
    }

    @Test
    fun escapeSpecialCharactersInWrite() {
        val contact = Contact(
            id = 3,
            name = "王;五,测试",
            note = "第一行\n第二行\\结束",
        )
        val text = VCard.write(contact)
        assertTrue(text.contains("FN:王\\;五\\,测试\r\n"))
        assertTrue(text.contains("NOTE:第一行\\n第二行\\\\结束\r\n"))
        val draft = VCard.parse(text).single()
        assertEquals("王;五,测试", draft.name)
        assertEquals("第一行\n第二行\\结束", draft.note)
    }

    @Test
    fun parseHandlesCrlfLfAndFoldedLines() {
        val lf = "BEGIN:VCARD\nVERSION:3.0\nFN:张\n 三\nTEL:13800138000\nEND:VCARD\n"
        val drafts = VCard.parse(lf)
        assertEquals(1, drafts.size)
        assertEquals("张三", drafts.single().name)
        assertEquals("13800138000", drafts.single().phones.single().number)
    }

    @Test
    fun parseQuotedPrintableWithCharset() {
        // "张三" 的 UTF-8 百分号编码：E5 BC A0 E4 B8 89
        val qp = "BEGIN:VCARD\r\nVERSION:2.1\r\nFN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=E5=BC=A0=E4=B8=89\r\n" +
            "NOTE;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=E4=BD=A0=\r\n=E5=A5=BD\r\nEND:VCARD\r\n"
        val draft = VCard.parse(qp).single()
        assertEquals("张三", draft.name)
        assertEquals("你好", draft.note)
    }

    @Test
    fun parseQuotedPrintableWithGbkCharset() {
        // "张三" 的 GBK 编码：D5 C5 C8 FD
        val qp = "BEGIN:VCARD\r\nVERSION:2.1\r\nFN;CHARSET=GBK;ENCODING=QUOTED-PRINTABLE:=D5=C5=C8=FD\r\nEND:VCARD\r\n"
        assertEquals("张三", VCard.parse(qp).single().name)
    }

    @Test
    fun parseTypesAndGroupPrefixAndLowercase() {
        val text = """
            BEGIN:VCARD
            VERSION:3.0
            item1.FN:Alice
            item1.TEL;type=cell;type=pref:+1-555-0100
            TEL;TYPE=HOME:010-88888888
            EMAIL;TYPE=INTERNET:alice@example.com
            EMAIL;TYPE=HOME:alice@home.com
            ADR;TYPE=WORK:;;街道 1 号;城市;;100000;中国
            N:Doe;John;;;
            END:VCARD
        """.trimIndent().replace("\n", "\r\n")
        val draft = VCard.parse(text).single()
        assertEquals("Alice", draft.name)
        assertEquals(PhoneType.MOBILE, draft.phones[0].type)
        assertEquals(PhoneType.HOME, draft.phones[1].type)
        assertEquals(EmailType.OTHER, draft.emails[0].type)
        assertEquals(EmailType.HOME, draft.emails[1].type)
        assertEquals("街道 1 号 城市 100000 中国", draft.addresses.single().address)
        assertEquals(AddressType.WORK, draft.addresses.single().type)
    }

    @Test
    fun parseNameFromNWhenFnMissing() {
        val text = "BEGIN:VCARD\r\nVERSION:3.0\r\nN:Doe;John;;;\r\nEND:VCARD\r\n"
        assertEquals("John Doe", VCard.parse(text).single().name)
    }

    @Test
    fun parseDateVariants() {
        val text = "BEGIN:VCARD\r\nVERSION:4.0\r\nFN:甲\r\nBDAY:19900501\r\nANNIVERSARY;TYPE=wedding:--1001\r\nEND:VCARD\r\n"
        val draft = VCard.parse(text).single()
        assertEquals(ContactDate(1990, 5, 1), draft.birthday)
        assertEquals(ContactDate(null, 10, 1), draft.anniversary)
    }

    @Test
    fun parseSkipsEmptyCardsAndUnknownProperties() {
        val text = "BEGIN:VCARD\r\nVERSION:3.0\r\nPHOTO;ENCODING=b:AAAA\r\nEND:VCARD\r\n" +
            "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:有效\r\nX-CUSTOM:忽略\r\nEND:VCARD\r\n"
        val drafts = VCard.parse(text)
        assertEquals(1, drafts.size)
        assertEquals("有效", drafts.single().name)
        assertNull(drafts.single().phones.firstOrNull())
    }

    @Test
    fun parseToleratesMissingEnd() {
        val drafts = VCard.parse("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:残缺名片\r\nTEL:13800138000\r\n")
        assertEquals("残缺名片", drafts.single().name)
    }

    @Test
    fun parseEmptyOrGarbageReturnsEmptyList() {
        assertTrue(VCard.parse("").isEmpty())
        assertTrue(VCard.parse("hello world\r\nnot a vcard").isEmpty())
    }

    @Test
    fun decodeBytesStripsUtf8BomAndFallsBackToGbk() {
        val content = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:张三\r\nEND:VCARD\r\n"
        assertEquals(content, VCard.decode(content.toByteArray(Charsets.UTF_8)))
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + content.toByteArray(Charsets.UTF_8)
        assertEquals(content, VCard.decode(bom))
        // GBK 编码的整张名片（UTF-8 解码会失败）：FN 的“张三”为 D5 C5 C8 FD
        val gbk = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(0xD5.toByte(), 0xC5.toByte(), 0xC8.toByte(), 0xFD.toByte()) +
            "\r\nEND:VCARD\r\n".toByteArray(Charsets.US_ASCII)
        assertEquals("张三", VCard.parse(VCard.decode(gbk)).single().name)
    }

    @Test
    fun writeAndParseExtendedFields() {
        val contact = Contact(
            id = 1,
            name = "张三",
            nickname = "小张",
            phones = listOf(
                ContactPhone("13800138000", PhoneType.MOBILE),
                ContactPhone("010-12345678", PhoneType.WORK),
                ContactPhone("021-11112222", PhoneType.FAX_WORK),
                ContactPhone("021-33334444", PhoneType.FAX_HOME),
                ContactPhone("123456", PhoneType.PAGER),
                ContactPhone("020-55556666", PhoneType.CALLBACK),
                ContactPhone("028-77778888", PhoneType.OTHER),
            ),
            websites = listOf(
                ContactWebsite("https://zhangsan.example.com", WebsiteType.HOMEPAGE),
                ContactWebsite("https://blog.example.com", WebsiteType.BLOG),
                ContactWebsite("https://work.example.com", WebsiteType.WORK),
                ContactWebsite("https://other.example.com", WebsiteType.OTHER),
            ),
            relations = listOf(
                ContactRelation("张大", RelationType.PARENT),
                ContactRelation("张小", RelationType.CHILD),
                ContactRelation("李四", RelationType.FRIEND),
                ContactRelation("王经理", RelationType.MANAGER),
                ContactRelation("表姐", RelationType.RELATIVE),
                ContactRelation("邻居", RelationType.OTHER),
            ),
            ims = listOf(
                ContactIm("10001", ImType.QQ),
                ContactIm("wx_zhangsan", ImType.WECHAT),
                ContactIm("zhangsan.skype", ImType.SKYPE),
                ContactIm("other_im", ImType.OTHER),
            ),
        )
        val text = VCard.write(contact)
        assertTrue(text.contains("NICKNAME:小张\r\n"))
        assertTrue(text.contains("TEL;TYPE=WORK,FAX:021-11112222\r\n"))
        assertTrue(text.contains("TEL;TYPE=HOME,FAX:021-33334444\r\n"))
        assertTrue(text.contains("TEL;TYPE=PAGER:123456\r\n"))
        assertTrue(text.contains("TEL;TYPE=CALLBACK:020-55556666\r\n"))
        assertTrue(text.contains("TEL;TYPE=VOICE:028-77778888\r\n"))
        assertTrue(text.contains("URL;TYPE=HOMEPAGE:https://zhangsan.example.com\r\n"))
        assertTrue(text.contains("RELATED;TYPE=MANAGER:王经理\r\n"))
        assertTrue(text.contains("IMPP;TYPE=WECHAT:wx_zhangsan\r\n"))

        val draft = VCard.parse(text).single()
        assertEquals("小张", draft.nickname)
        assertEquals(contact.phones, draft.phones)
        assertEquals(contact.websites, draft.websites)
        assertEquals(contact.relations, draft.relations)
        assertEquals(contact.ims, draft.ims)
    }

    @Test
    fun parseLegacyExtendedProperties() {
        val text = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Alice
            NICKNAME:Ally
            TEL;TYPE=CELL;TYPE=FAX:010-99999999
            TEL;TYPE=FAX;TYPE=HOME:020-88888888
            TEL;TYPE=FAX:030-77777777
            TEL;TYPE=WORK:040-66666666
            URL;TYPE=HOME:https://alice.example.com
            URL;TYPE=WORK:https://work.alice.example.com
            X-RELATION;TYPE=SPOUSE:Bob
            RELATED;TYPE=COLLEAGUE:Carol
            RELATED;TYPE=CUSTOM:Dave
            X-QQ:12345
            X-WECHAT:alice_wx
            IMPP;TYPE=SKYPE:alice.skype
            END:VCARD
        """.trimIndent().replace("\n", "\r\n")
        val draft = VCard.parse(text).single()
        assertEquals("Ally", draft.nickname)
        assertEquals(
            listOf(
                ContactPhone("010-99999999", PhoneType.MOBILE),
                ContactPhone("020-88888888", PhoneType.FAX_HOME),
                ContactPhone("030-77777777", PhoneType.FAX_WORK),
                ContactPhone("040-66666666", PhoneType.WORK),
            ),
            draft.phones,
        )
        assertEquals(
            listOf(
                ContactWebsite("https://alice.example.com", WebsiteType.HOMEPAGE),
                ContactWebsite("https://work.alice.example.com", WebsiteType.WORK),
            ),
            draft.websites,
        )
        assertEquals(
            listOf(
                ContactRelation("Bob", RelationType.RELATIVE),
                ContactRelation("Carol", RelationType.MANAGER),
                ContactRelation("Dave", RelationType.OTHER),
            ),
            draft.relations,
        )
        assertEquals(
            listOf(
                ContactIm("12345", ImType.QQ),
                ContactIm("alice_wx", ImType.WECHAT),
                ContactIm("alice.skype", ImType.SKYPE),
            ),
            draft.ims,
        )
    }

    @Test
    fun parseStopsAtImportCardLimit() {
        val sb = StringBuilder()
        for (i in 1..5001) {
            sb.append("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:联系人$i\r\nEND:VCARD\r\n")
        }
        // 末尾再塞一张缺少 END:VCARD 的残缺名片，仍不能突破上限
        sb.append("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:残缺\r\n")
        val drafts = VCard.parse(sb.toString())
        assertEquals(5000, drafts.size)
        assertEquals("联系人1", drafts.first().name)
        assertEquals("联系人5000", drafts.last().name)
    }
}

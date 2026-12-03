package Util;

import com.github.luben.zstd.Zstd;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Vector;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StrTools {

    private static final Logger log = LoggerFactory.getLogger(StrTools.class);

    // static char BACKSLASHASCII = (char) 92;
    public static final String BACKSLASH = "\\\\";
    public static final String DOUBLEBACKSLASH = BACKSLASH + BACKSLASH;

    public static String getPeriodOfTime(long beginTime, long endTime) {
        if (beginTime == endTime) {
            return "0 毫秒";
        }
        if (beginTime > endTime) {
            return "计时有误";
        }
        long periodOfTime = endTime - beginTime;
        long hourTime = periodOfTime / 3600000L;
        long minuteTime = periodOfTime % 3600000L / 60000L;
        long secondTime = periodOfTime % 3600000L % 60000L / 1000L;
        long millisecondTime = periodOfTime % 3600000L % 60000L % 1000L;
        StringBuilder timeStr = new StringBuilder();
        if (hourTime > 0L) {
            timeStr.append(hourTime).append("时 ");
        }
        if (minuteTime > 0L) {
            timeStr.append(minuteTime).append("分 ");
        }
        if (secondTime > 0L) {
            timeStr.append(secondTime).append("秒 ");
        }
        if (millisecondTime > 0L) {
            timeStr.append(millisecondTime).append("毫秒 ");
        }
        return timeStr.toString();
    }

    public static String getEngPeriodOfTime(long beginTime, long endTime) {
        if (beginTime == endTime) {
            return "0 ms";
        }
        if (beginTime > endTime) {
            return "Time Err!";
        }
        long periodOfTime = endTime - beginTime;
        long hourTime = periodOfTime / 3600000L;
        long minuteTime = periodOfTime % 3600000L / 60000L;
        long secondTime = periodOfTime % 3600000L % 60000L / 1000L;
        long millisecondTime = periodOfTime % 3600000L % 60000L % 1000L;
        StringBuilder timeStr = new StringBuilder();
        if (hourTime > 0L) {
            timeStr.append(hourTime).append("h ");
        }
        if (minuteTime > 0L) {
            timeStr.append(minuteTime).append("m ");
        }
        if (secondTime > 0L) {
            timeStr.append(secondTime).append("s ");
        }
        if (millisecondTime > 0L) {
            timeStr.append(millisecondTime).append("ms ");
        }
        return timeStr.toString();
    }


    public static Object formatNull(Object object) {
        if ((object == null) || (object.equals("null")) || (object.equals("NULL"))) {
            return "";
        }
        return object;
    }

    public static int getIntegerObjectValue(Object object) {
        if ((object == null) || (object == " ")) {
            return -1;
        }
        return Integer.parseInt(object.toString());
    }

    public static String getStrDateTime() {
        return getStrDateTime("yyyy/MM/dd HH:mm:ss");
    }

    public static String getStrDateTime(String formatString) {
        return new SimpleDateFormat(formatString).format(new Date());
    }

    public static boolean comeChina(String name) throws SQLException {
        String pre = "[\\u4E00-\\u9FA5]+";
        String str1 = name;
        for (int i = 0; i < str1.length(); i++) {
            String test = str1.substring(i, i + 1);
            if (test.matches(pre)) {
                return true;
            }
        }
        return false;
    }

    public static List<Object> distList(List<Object> l) {
        Set<Object> s = new HashSet<>(l);
        return new ArrayList<>(s);
    }

    public static String[] distList(String[] str) {
        List<String> l = Arrays.asList(str);
        Set<String> s = new HashSet<>(l);
        return s.toArray(new String[0]);
    }

    public static boolean isNumber(String number, String compareString) {
        String tNumber = compareString;
        for (int n = 0; n < number.length(); n++) {
            if (tNumber.indexOf(number.charAt(n)) == -1) {
                return false;
            }
        }
        return true;
    }

    public static Vector<String> strSplit(String str, String Delimiter) {
        if (!str.endsWith(Delimiter)) {
            str = str + Delimiter;
        }
        Vector<String> v = new Vector<>();
        int beginidx = 0;
        int strlen = str.length();
        while (beginidx < strlen) {
            int endidx = str.indexOf(Delimiter, beginidx);
            v.add(str.substring(beginidx, endidx));
            beginidx = endidx + 1;
        }
        return v;
    }

    public static String getHexString(String str) {
        StringBuilder res = new StringBuilder();
        char[] as = str.toCharArray();
        for (char a : as) {
            // System.out.println(Integer.toHexString(256));
            if ((int) a >= 255) {
                String hexString = Integer.toHexString(a).toUpperCase();
                while (hexString.length() < 4) {
                    hexString = "0" + hexString;
                }
                res.append("\\(").append(hexString).append(")");
            } else {
                res.append(a);
            }
        }
        return res.toString();
    }

    public static void appendln(StringBuffer sb, CharSequence str) {
        sb.append(str);
        sb.append("\n");
    }

    public static void appendSpaceLine(StringBuffer sb) {
        // sb.append(System.getProperty("line.separator"));
        sb.append("\n");
    }

    public static String getSameCharacters(String c, int num) {
        return String.join("", Collections.nCopies(num, c));
    }

    public static String addBackSlash(String str, String chars) {
        return str.replaceAll(chars, BACKSLASH + chars);
    }

    public static String addDoubleBackSlash(String str, String chars) {
        return str.replaceAll(chars, DOUBLEBACKSLASH + chars);
    }

    public static String addEscape(String str, String chars) {
        for (char c : chars.toCharArray()) {
            switch ((int) c) {
                case 34:
                    str = addBackSlash(str, "\"");
                    break;
                case 37:
                    str = addBackSlash(str, "%");
                    break;
                case 39:
                    str = addBackSlash(str, "'");
                    break;

                case 44:
                    str = addBackSlash(str, ",");
                    break;
                case 46:
                    str = addBackSlash(str, "\\.");
                    break;
                case 58:
                    str = addBackSlash(str, ":");
                    break;
                case 59:
                    str = addBackSlash(str, ";");
                    break;
                case 61:
                    str = addBackSlash(str, "=");
                    break;
                case 91:
                    str = addBackSlash(str, "\\[");
                    break;
                case 93:
                    str = addBackSlash(str, "\\]");
                    break;
            }
        }
        return str;
    }

    public static String addDoubleEscape(String str, String chars) {
        for (char c : chars.toCharArray()) {
            switch ((int) c) {
                case 34:
                    str = addDoubleBackSlash(str, "\"");
                    break;
                case 37:
                    str = addDoubleBackSlash(str, "%");
                    break;
                case 39:
                    str = addDoubleBackSlash(str, "'");
                    break;
                case 44:
                    str = addDoubleBackSlash(str, ",");
                    break;
                case 46:
                    str = addDoubleBackSlash(str, "\\.");
                    break;
                case 58:
                    str = addDoubleBackSlash(str, ":");
                    break;
                case 59:
                    str = addDoubleBackSlash(str, ";");
                    break;
                case 61:
                    str = addDoubleBackSlash(str, "=");
                    break;
                case 91:
                    str = addDoubleBackSlash(str, "\\[");
                    break;
                case 93:
                    str = addDoubleBackSlash(str, "\\]");
                    break;
            }
        }
        return str;
    }

    public static String replaceEscape(String str) {
        str = addDoubleBackSlash(str, BACKSLASH);
        return str;
    }

    public static String keyFormat(String k, boolean noBlack) {
        if (noBlack) {
            return k.replaceAll("[ \b\r\n\t]", "").toUpperCase();
        } else {
            return k.replaceAll("[\b\r\n\t]", "").toUpperCase().trim();
        }
    }

    // 右补空格
    public static String addSpaceR(String str, int maxLen) {
        int length = str.length();
        int lengthb = str.getBytes(StandardCharsets.UTF_8).length;
//        if (lengthb > length) {
//            System.out.println(str);
//            System.out.println(length);
//            System.out.println(lengthb);
//        }
        int doubleCharNumber = (lengthb - length) / 2;
        maxLen = Math.max(maxLen - doubleCharNumber, 4);
        String f = "%-" + maxLen + "s";
        str = String.format(f, str);
        return str;
    }

    // 左补空格
    public static String addSpaceL(String str, int maxLen) {
        int length = str.length();
        int lengthb = str.getBytes(StandardCharsets.UTF_8).length;
        int doubleCharNumber = (lengthb - length) / 2;
        maxLen = Math.max(maxLen - doubleCharNumber, 4);
        String f = "%" + maxLen + "s";
        str = String.format(f, str);
        return str;
    }


    /**
     * 格式化字符串，单行时忽略saveSpaceL的值，只会在右侧添加空格。</br>
     * 多行时会在第二行开始添加左侧空格。且只会在最后一行右补空格</br>
     * 注：多行处理时不会特意处理单、双引号，括号等包裹，如包含则该方法不适用。
     *
     * @param str        需格式化的字符串
     * @param saveSpaceL 左侧空格数
     * @param spaceR     右侧空格数
     * @param isTrim     是否需要trim
     * @return 处理后结果
     */
    public static String valueFormat(String str, int saveSpaceL, int spaceR, boolean isTrim, String lineSeparator) {
        if (lineSeparator == null) {
            lineSeparator = System.lineSeparator();
        }
        String[] lines = str.split("\\r?\\n");

        // 单行，忽略saveSpaceL直接返回右侧空格
        if (lines.length == 1) {
            return addSpaceR(isTrim ? str.trim() : str, spaceR);
        }

        //多行，最后一行加右空格
//        String line = isTrim ? lines[0].trim() : lines[0];
        StringBuilder res = new StringBuilder();
        String line = lines[0];
        res.append(isTrim ? line.trim() : line);
        String hiti = lineSeparator + addSpaceL("", saveSpaceL);
        for (int i = 1; i < lines.length; i++) {
            line = isTrim ? lines[i].trim() : lines[i];
            if (i + 1 == lines.length) {
                line = addSpaceR(line, spaceR - saveSpaceL);
            }
            res.append(hiti + line);
        }
        return res.toString();
    }

    public static ArrayList<String> findLinuxParams(String str) {
        ArrayList<String> placeholders = new ArrayList<>();

        // 定义正则表达式模式
        String regex = "\\$\\{[^}]+\\}";
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(str);

        // 查找所有匹配的占位符
        while (matcher.find()) {
            placeholders.add(matcher.group());
        }

        return placeholders;
    }

    /**
     * 十进制对数字自定义字典转换
     *
     * @param decimal    十进制数
     * @param dictionary 字典
     * @return 转换后的值
     */
    public static String decimalToCustomBase(int decimal, char[] dictionary) {
        // 如果数字为0，直接返回'g'
        if (decimal == 0) {
            return "" + dictionary[0];
        }
        int dictionaryLength = dictionary.length;

        StringBuilder result = new StringBuilder();

        // 转换过程：取余数，余数对应字母
        while (decimal > 0) {
            int remainder = decimal % dictionaryLength;  // 取余数
            result.insert(0, dictionary[remainder]);  // 将对应字母插入到字符串前面
            decimal /= dictionaryLength;  // 整除
        }
        return result.toString();
    }

    public static String getMACAddress() {
        String macAddress = "NA";
        try {
            InetAddress localHost = InetAddress.getLocalHost();
            NetworkInterface networkInterface = NetworkInterface.getByInetAddress(localHost);
            if (networkInterface != null) {
                byte[] mac = networkInterface.getHardwareAddress();
                if (mac != null) {
                    StringBuilder sb = new StringBuilder();
                    for (byte b : mac) {
                        sb.append(String.format("%02X-", b));
                    }
                    if (sb.length() > 0) {
                        sb.setLength(sb.length() - 1); // 去掉最后的 "-"
                    }
                    macAddress = sb.toString();
//                    System.out.println("MAC 地址: " + sb);
                } else {
                    log.warn("无法获取 MAC 地址");
                }
            } else {
                log.warn("无法获取网络接口");
            }
        } catch (Exception e) {
            log.warn("获取 MAC 地址失败", e);
        }
        return macAddress;
    }


    /**
     * Zstd 压缩 + Base64 编码（适配 varchar 存储）
     *
     * @param original 原始字符串
     * @return Base64 编码后的压缩字符串（可直接存 varchar）
     */
    public static String zstdCompressToBase64(String original, Charset charset) {
        if (original == null || original.length() < 1000) {
            return original;
        }
        if (charset == null) {
            charset = StandardCharsets.UTF_8;
        }

        byte[] originalBytes = original.getBytes(charset);
        // 3. Zstd 最大压缩比配置（核心：级别22 ）
        byte[] compressedBytes = Zstd.compress(originalBytes, 22);
        // URL 安全的 Base64（替换 +/ 为 -_）+ 去掉填充符 =，节省 varchar 存储空间
        return Base64.getUrlEncoder().withoutPadding().encodeToString(compressedBytes);
    }


    /**
     * Base64 解码 + Zstd 解压（从 varchar 还原）
     *
     * @param base64Str 从 varchar 取出的 Base64 压缩字符串
     * @return 原始字符串
     */
    public static String zstdDecompressFromBase64(String base64Str, Charset charset) {
        if (base64Str == null || base64Str.isEmpty()) {
            return "";
        }
        if (charset == null) {
            charset = StandardCharsets.UTF_8;
        }

        // base流还原
        byte[] compressedBytes = Base64.getUrlDecoder().decode(base64Str);
        byte[] originalBytes = Zstd.decompress(compressedBytes);
        return new String(originalBytes, charset);
    }


//    public static void main(String[] args) throws Exception {
//        String str = ",CASE WHEN  NVL(T9.G31_BOND_CL,CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END)='外国债券'  THEN NVL(T9.DURAN,TO_NUMBER(TO_CHAR(TO_DATE(NVL(T9.exp_day,P2.EXPIRE_DT),'YYYYMMDD')-TO_DATE('${TXN_DT}','YYYYMMDD')))/365)\n" + "     ELSE\n" + "     NVL(T9.DURAN,CASE WHEN  P1.SECURITY_NAME='19华集01' THEN  T6.m_mduration  ELSE T5.m_mduration END)\n" + "     END  -----当G31债券分类='外国债券' 时，则“久期”字段规则：=（到期日期-数据日期/365        AS DURAN                                  --久期\n" + "   ,CASE WHEN T9.FULL_NAME IS NULL THEN (CASE WHEN  P1.SECURITY_NAME='19华集01' THEN '华晨汽车集团控股有限公司公开发行2019年公司债券(第一期)' ELSE T2.SECFULLNAME END) ELSE T9.FULL_NAME  END  AS FULL_NAME                              --全称\n" + "   ,CASE WHEN T9.APRS_NET_PRICE IS NULL THEN  (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    T6.mcprice ELSE T5.mcprice END) ELSE T9.APRS_NET_PRICE  END  AS APRS_NET_PRICE                         --估值净价\n" + "   ,CASE WHEN  T9.APRS_FULL_PRICE IS NULL THEN (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    T6.mdprice  ELSE  T5.mdprice  END) ELSE T9.APRS_FULL_PRICE  END  AS APRS_FULL_PRICE                        --估值全价\n" + "   ,CASE WHEN T9.BOND_ITEM_RATING IS NULL THEN (DECODE(P1.SECURITY_NAME,'19华集01','C',\n" + "     case when T8.RATINGTYPE='02' then DECODE(T8.RATING,\n" + "     '01','AAA+','02','AAA','03','AAA-','04','AA+','05','AA','06','AA-','07','A+','08','A','09','A-','10','A-1','11','A-2','12','A-3','13','BBB+','14','BBB',\n" + "     '15','BBB-','16','BB+','17','BB','18','BB-','19','B+','20','B','21','B-','22','CCC+','23','CCC','24','CCC-','25','CC+','26','CC','27','CC-','28','C+',\n" + "     '29','C','30','C-','31','D','0') end)) ELSE T9.BOND_ITEM_RATING  END  AS BOND_ITEM_RATING                       --债项评级\n" + "   ,CASE WHEN T9.MAINBODY_RATING IS  NULL THEN (DECODE(P1.SECURITY_NAME,'19华集01','C',case when T7.RATINGTYPE='01' then DECODE(T7.RATING,\n" + "     '01','AAA+','02','AAA','03','AAA-','04','AA+','05','AA','06','AA-','07','A+','08','A','09','A-','10','A-1','11','A-2','12','A-3','13','BBB+','14','BBB',\n" + "     '15','BBB-','16','BB+','17','BB','18','BB-','19','B+','20','B','21','B-','22','CCC+','23','CCC','24','CCC-','25','CC+','26','CC','27','CC-','28','C+',\n" + "     '29','C','30','C-','31','D','0') END)) ELSE T9.MAINBODY_RATING  END  AS MAINBODY_RATING                        --主体评级\n" + "   ,CASE WHEN  T9.CO_ATTR IS NULL THEN (CASE WHEN  P1.SECURITY_NAME='19华集01'   THEN '国有企业' else DECODE(T3.party_type2,'01','国有企业','02','集体企业','03','私营企业','99','其他') end) ELSE T9.CO_ATTR  END  AS CO_ATTR                                --公司属性\n" + "   ,CASE WHEN  T9.INC_RGST_NO IS NULL THEN (DECODE(P1.SECURITY_NAME,'19华集01','91210000744327380Q',T3.insititute_code)) ELSE T9.INC_RGST_NO END  AS INC_RGST_NO                            --工商登记号\n" + "   ,T9.OIBC                                                       AS OIBC                                   --组织机构代码\n" + "   ,case when   P1.SECURITY_NAME='19华集01'   then  '制造业'         \n" + "     else DECODE(T3.industry,'01','农、林、牧、渔业','02','采矿业','03','制造业','04','电力、热力、燃气及水生产和供应业'\n" + "     ,'05','建筑业','06','批发和零售业','07','交通运输、仓储和邮政业','08','住宿和餐饮业','09','信息传输、软件和信息技术服务业'\n" + "     ,'10','金融业','11','房地产','12','租赁和商务服务业','13','科学研究和技术服务业','14','水利、环境和公共设施管理业'\n" + "     ,'15','居民服务、修理和其他服务业','16','教育','17','卫生和社会工作','18','文化、体育和娱乐业'\n" + "     ,'19','公共管理、社会保障和社会组织','20','国际组织')  end                     AS CHN_STD_LEVEL1_CL                      --国标一级分类\n" + "   ,case when   P1.SECURITY_NAME='19华集01'   then  '汽车制造业'       \n" + "     else DECODE(T3.industry2,'A01','农业',\n" + "     'A02','林业',\n" + "     'A03','畜牧业',\n" + "     'A04','渔业',\n" + "     'A05','农、林、牧、渔服务业',\n" + "     'B06','煤炭开采和洗选业',\n" + "     'B07','石油和天然气开采业',\n" + "     'B08','黑色金属矿采选业',\n" + "     'B09','有色金属矿采选业',\n" + "     'B10','非金属矿采选业',\n" + "     'B11','开采辅助活动',\n" + "     'B12','其他采矿业',\n" + "     'C13','农副食品加工业',\n" + "     'C14','食品制造业',\n" + "     'C15','酒、饮料和精制茶制造业',\n" + "     'C16','烟草制品业',\n" + "     'C17','纺织业',\n" + "     'C18','纺织服装、服饰业',\n" + "     'C19','皮革、毛皮、羽毛及其制品和制鞋业',\n" + "     'C20','木材加工和木、竹、藤、棕、草制品业',\n" + "     'C21','家具制造业',\n" + "     'C22','造纸及纸制品业',\n" + "     'C23','印刷业和记录媒介的复制业',\n" + "     'C24','文教、工美、体育和娱乐用品制造业',\n" + "     'C25','石油加工、炼焦及核燃料加工业',\n" + "     'C26','化学原料和化学制品制造业',\n" + "     'C27','医药制造业',\n" + "     'C28','化学纤维制造业',\n" + "     'C29','橡胶和塑料制品业',\n" + "     'C30','非金属矿物制品业',\n" + "     'C31','黑色金属冶炼及压延加工业',\n" + "     'C32','有色金属冶炼及压延加工业',\n" + "     'C33','金属制品业',\n" + "     'C34','通用设备制造业',\n" + "     'C35','专用设备制造业',\n" + "     'C36','汽车制造业',\n" + "     'C37','铁路、船舶、航空航天和其他运输设备制造业',\n" + "     'C38','电气机械和器材制造业',\n" + "     'C39','计算机、通信和其他电子设备制造业',\n" + "     'C40','仪器仪表制造业',\n" + "     'C41','其他制造业',\n" + "     'C42','废弃资源综合利用业',\n" + "     'C43','金属制品、机械和设备修理业',\n" + "     'D44','电力、热力生产和供应业',\n" + "     'D45','煤气生产和供应业',\n" + "     'D46','水的生产和供应业',\n" + "     'E47','房屋建筑业',\n" + "     'E48','土木工程建筑业',\n" + "     'E49','建筑安装业',\n" + "     'E50','建筑装饰和其他建筑业',\n" + "     'F51','批发业',\n" + "     'F52','零售业',\n" + "     'G53','铁路运输业',\n" + "     'G54','道路运输业',\n" + "     'G55','水上运输业',\n" + "     'G56','航空运输业',\n" + "     'G57','管道运输业',\n" + "     'G58','装卸搬运和其他运输服务业',\n" + "     'G59','仓储业',\n" + "     'G60','邮政业',\n" + "     'H61','住宿业',\n" + "     'H62','餐饮业',\n" + "     'I63','电信、广播电视和卫星传输服务',\n" + "     'I64','互联网和相关服务',\n" + "     'I65','软件和信息技术服务业',\n" + "     'J66','货币金融服务',\n" + "     'J67','资本市场服务',\n" + "     'J68','保险业',\n" + "     'J69','其他金融业',\n" + "     'K70','房地产业',\n" + "     'L71','租赁业',\n" + "     'L72','商务服务业',\n" + "     'M73','研究与试验发展',\n" + "     'M74','专业技术服务业',\n" + "     'M75','科技推广和应用服务业',\n" + "     'N76','水利管理业',\n" + "     'N77','生态保护和环境治理业',\n" + "     'N78','公共设施管理业',\n" + "     'O79','居民服务业',\n" + "     'O80','机动车、电子产品和日用产品修理业',\n" + "     'O81','其他服务业',\n" + "     'P82','教育',\n" + "     'Q83','卫生',\n" + "     'Q84','社会工作',\n" + "     'R85','新闻和出版业',\n" + "     'R86','广播、电视、电影和影视录音制作业',\n" + "     'R87','文化艺术业',\n" + "     'R88','体育',\n" + "     'R89','娱乐业',\n" + "     'S90','中国共产党机关',\n" + "     'S91','国家机构',\n" + "     'S92','人民政协、民主党派',\n" + "     'S93','社会保障',\n" + "     'S94','群众团体、社会团体和其他成员组织',\n" + "     'S95','基层群众自治组织',\n" + "     'T96','国际组织')  end                                           AS CHN_STD_LEVEL2_CL                      --国标二级分类\n" + "   ,NVL(T9.RSG_TCH_PPS,CASE WHEN P1.SECURITY_NAME='19华集01' THEN '本期公司债券募集资金扣除发行费用后,拟将10亿元用于补充流动资金,10亿元用于偿还债务' ELSE (CASE WHEN octet_length(T2.MJZJYT)<=1000 THEN T2.MJZJYT END) END)  AS RSG_TCH_PPS                            --募集资金用途\n" + "   ,CASE WHEN T9.APRS IS NULL THEN (CASE WHEN (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mcprice,0) ELSE NVL(T5.mcprice,0) END)=0 then (case when (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mdprice,0)  ELSE  NVL(T5.mdprice,0)  END)=0 then 1 else (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mdprice,0)  ELSE  NVL(T5.mdprice,0)  END)/100 end )\n" + "     ELSE (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mcprice,0) ELSE NVL(T5.mcprice,0) END)/100 END)  ELSE  T9.APRS  END  AS APRS                                   --估值\n" + "   ,CASE WHEN T9.FR_WRTH_2 IS  NULL THEN (P1.FCVL_AMT*(CASE WHEN (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mcprice,0) ELSE NVL(T5.mcprice,0) END)=0 then (case when (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mdprice,0)  ELSE  NVL(T5.mdprice,0)  END)=0 then 1 else (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mdprice,0)  ELSE  NVL(T5.mdprice,0)  END)/100 end )\n" + "     ELSE (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mcprice,0) ELSE NVL(T5.mcprice,0) END)/100 END)) ELSE T9.FR_WRTH_2 END  AS FR_WRTH_2                              --公允价值2\n" + "   ,CASE WHEN T9.FR_DECRS_BOOK IS NULL THEN (P1.FCVL_AMT*(CASE WHEN (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mcprice,0) ELSE NVL(T5.mcprice,0) END)=0 then (case when (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mdprice,0)  ELSE  NVL(T5.mdprice,0)  END)=0 then 1 else (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mdprice,0)  ELSE  NVL(T5.mdprice,0) END)/100 end )\n" + "     ELSE (CASE WHEN   P1.SECURITY_NAME='19华集01'   THEN    NVL(T6.mcprice,0) ELSE NVL(T5.mcprice,0) END)/100 END)-(CASE\n" + "     WHEN P1.PTY_TYPE = '交易性金融资产' THEN\n" + "     P1.NET_PRICE_COST + P1.FAIR_VALUE_ADJ --净价成本+公允价值变动\n" + "     WHEN P1.PTY_TYPE = '可供出售金融资产' THEN\n" + "     P1.HOLD_DNMN + P1.INTR_ADJ + P1.FAIR_VALUE_ADJ --持有面额+利息调整+公允价值变动\n" + "     ELSE\n" + "     P1.HOLD_DNMN + P1.INTR_ADJ\n" + "     END --持有面额+公允价值变动\n" + "     + CASE\n" + "     WHEN P2.IS_DISC = '1' OR\n" + "     (P2.IS_DISC = '0' AND P1.INT_RAT_MD IN ('3', '5')) THEN\n" + "     P1.INT_COST\n" + "     ELSE\n" + "     0\n" + "     END)) ELSE T9.FR_DECRS_BOOK END                              AS FR_BOOK                                --公允-账面\n" + "   ,CASE  WHEN  T9.REFR_G31_RATING IS NULL  THEN  NVL(DECODE(P1.SECURITY_NAME,'19华集01','C',\n" + "     case when T8.RATINGTYPE='02' then DECODE(T8.RATING,\n" + "     '01','AAA+','02','AAA','03','AAA-','04','AA+','05','AA','06','AA-','07','A+','08','A','09','A-','10','A-1','11','A-2','12','A-3','13','BBB+','14','BBB',\n" + "     '15','BBB-','16','BB+','17','BB','18','BB-','19','B+','20','B','21','B-','22','CCC+','23','CCC','24','CCC-','25','CC+','26','CC','27','CC-','28','C+',\n" + "     '29','C','30','C-','31','D','0') end),\n" + "     DECODE(P1.SECURITY_NAME,'19华集01','C',case when T7.RATINGTYPE='01' then DECODE(T7.RATING,\n" + "     '01','AAA+','02','AAA','03','AAA-','04','AA+','05','AA','06','AA-','07','A+','08','A','09','A-','10','A-1','11','A-2','12','A-3','13','BBB+','14','BBB',\n" + "     '15','BBB-','16','BB+','17','BB','18','BB-','19','B+','20','B','21','B-','22','CCC+','23','CCC','24','CCC-','25','CC+','26','CC','27','CC-','28','C+',\n" + "     '29','C','30','C-','31','D','0') END)) ELSE  T9.REFR_G31_RATING  END  AS REFR_G31_RATING                        --参考G31评级\n" + "   ,CASE  WHEN  T9.IOIN_REMT IS  NULL   THEN  (CASE WHEN  REGEXP_LIKE((  case when   P1.SECURITY_NAME='19华集01'   then  '辽宁省'   WHEN P2.PUBL_NAME='财政部' then '北京市'  WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='地方政府债'  THEN  (CASE WHEN P2.PUBL_NAME='新疆生产建设兵团财政局' THEN '新疆维吾尔自治区'  ELSE  REPLACE(P2.PUBL_NAME,'政府','') END)\n" + "     else DECODE(SUBSTR(T3.province,1,2),'11','北京市','12','天津市','13','河北省','14','山西省','15','内蒙古自治区','21','辽宁省','22','吉林省','23','黑龙江省','31','上海市'\n" + "     ,'32','江苏省','33','浙江省','34','安徽省','35','福建省','36','江西省','37','山东省','41','河南省','42','湖北省','43','湖南省','44','广东省'\n" + "     ,'45','广西壮族自治区','46','海南省','50','重庆市','51','四川省','52','贵州省','53','云南省','54','西藏自治区','61','陕西省','62','甘肃省'\n" + "     ,'63','青海省','64','宁夏回族自治区','65','新疆维吾尔自治区','71','台湾省','81','香港特别行政区','82','澳门特别行政区')  end),'江西省|安徽省|广东省') THEN '否'  ELSE '是' END)   ELSE  T9.IOIN_REMT  END  AS IOIN_REMT                              --是否异地\n" + "   ,CASE WHEN  T9.IOIN_TXN IS NULL   THEN  (CASE WHEN  P1.PTY_TYPE LIKE '%交易性%' then '是' else '否' END) ELSE T9.IOIN_TXN  END  AS IOIN_TXN                               --是否交易性\n" + "   ,NVL(T9.ANNUAL_YLD,((CASE  WHEN  T9.book_wrth  IS   NULL   THEN (CASE\n" + "     WHEN P1.PTY_TYPE = '交易性金融资产' THEN\n" + "     P1.NET_PRICE_COST + P1.FAIR_VALUE_ADJ --净价成本+公允价值变动\n" + "     WHEN P1.PTY_TYPE = '可供出售金融资产' THEN\n" + "     P1.HOLD_DNMN + P1.INTR_ADJ + P1.FAIR_VALUE_ADJ --持有面额+利息调整+公允价值变动\n" + "     ELSE\n" + "     P1.HOLD_DNMN + P1.INTR_ADJ\n" + "     END --持有面额+公允价值变动\n" + "     + CASE\n" + "     WHEN P2.IS_DISC = '1' OR\n" + "     (P2.IS_DISC = '0' AND P1.INT_RAT_MD IN ('3', '5')) THEN\n" + "     P1.INT_COST\n" + "     ELSE\n" + "     0\n" + "     END)  ELSE   T9.book_wrth  END)*NVL(P7.STAN_PRICE,1)\n" + "     )*(CASE WHEN  T9.par_int_rat IS NULL THEN (CASE\n" + "     WHEN P2.IS_DISC = '0' THEN\n" + "     P2.FCVL_RATE*100 --票面利率\n" + "     ELSE\n" + "     TO_NUMBER(P2.SALE_RATE) --标售利率\n" + "     END) ELSE T9.par_int_rat  END)/100)  /*年化收益=“账面价值金额_折币” * “票面利率”/ 100*/  AS ANNUAL_YLD                             --年化收益\n" + "   ,NVL(T9.WGHT_DURAN,((CASE  WHEN  T9.book_wrth  IS   NULL   THEN (CASE\n" + "     WHEN P1.PTY_TYPE = '交易性金融资产' THEN\n" + "     P1.NET_PRICE_COST + P1.FAIR_VALUE_ADJ --净价成本+公允价值变动\n" + "     WHEN P1.PTY_TYPE = '可供出售金融资产' THEN\n" + "     P1.HOLD_DNMN + P1.INTR_ADJ + P1.FAIR_VALUE_ADJ --持有面额+利息调整+公允价值变动\n" + "     ELSE\n" + "     P1.HOLD_DNMN + P1.INTR_ADJ\n" + "     END --持有面额+公允价值变动\n" + "     + CASE\n" + "     WHEN P2.IS_DISC = '1' OR\n" + "     (P2.IS_DISC = '0' AND P1.INT_RAT_MD IN ('3', '5')) THEN\n" + "     P1.INT_COST\n" + "     ELSE\n" + "     0\n" + "     END)  ELSE   T9.book_wrth  END)*NVL(P7.STAN_PRICE,1)\n" + "     )*(CASE WHEN  NVL(T9.G31_BOND_CL,CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END)='外国债券'  THEN NVL(T9.DURAN,TO_NUMBER(TO_CHAR(TO_DATE(NVL(T9.exp_day,P2.EXPIRE_DT),'YYYYMMDD')-TO_DATE('${TXN_DT}','YYYYMMDD')))/365)\n" + "     ELSE\n" + "     NVL(T9.DURAN,CASE WHEN  P1.SECURITY_NAME='19华集01' THEN  T6.m_mduration  ELSE T5.m_mduration END)\n" + "     END))  /*加权久期=“账面价值金额_折币” *  “久期”*/                          AS WGHT_DURAN                             --加权久期\n" + "   ,NVL(T9.WGHT_IVS_YR,((CASE  WHEN  T9.book_wrth  IS   NULL   THEN (CASE\n" + "     WHEN P1.PTY_TYPE = '交易性金融资产' THEN\n" + "     P1.NET_PRICE_COST + P1.FAIR_VALUE_ADJ --净价成本+公允价值变动\n" + "     WHEN P1.PTY_TYPE = '可供出售金融资产' THEN\n" + "     P1.HOLD_DNMN + P1.INTR_ADJ + P1.FAIR_VALUE_ADJ --持有面额+利息调整+公允价值变动\n" + "     ELSE\n" + "     P1.HOLD_DNMN + P1.INTR_ADJ\n" + "     END --持有面额+公允价值变动\n" + "     + CASE\n" + "     WHEN P2.IS_DISC = '1' OR\n" + "     (P2.IS_DISC = '0' AND P1.INT_RAT_MD IN ('3', '5')) THEN\n" + "     P1.INT_COST\n" + "     ELSE\n" + "     0\n" + "     END)  ELSE   T9.book_wrth  END)*NVL(P7.STAN_PRICE,1)\n" + "     )*NVL(T9.DURAN,TO_NUMBER(TO_CHAR(TO_DATE(NVL(T9.exp_day,P2.EXPIRE_DT),'YYYYMMDD')-TO_DATE('${TXN_DT}','YYYYMMDD')))/365))  /*加权剩余年份=“账面价值金额_折币” * 【（到期日期-数据日期）/365】*/  AS WGHT_RMAN_YR                           --加权剩余年份\n" + "   ,CASE  WHEN  T9.G31_BOND_CL IS NULL  THEN (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END) ELSE  T9.G31_BOND_CL  END                             AS G31_BOND_CL                            --G31债券分类\n" + "   ,CASE WHEN  T9.LV1_HQLA IS NULL  THEN (case when             \n" + "     (CASE WHEN P1.SECURITY_NAME like '%汇金%' THEN 1 ELSE 0 END)+\n" + "     (CASE WHEN (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END)='国债' THEN 1 ELSE 0 end)+\n" + "     (CASE WHEN (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END)='政策性金融债' THEN 1 ELSE 0 end)\n" + "     >0\n" + "     THEN '是'\n" + "     else '否' end)  ELSE T9.LV1_HQLA  END                         AS CNFRM_LEVEL1_DEFN                      --符合1级HQLA定义\n" + "   ,CASE  WHEN  T9.LV2A_HQLA IS NULL  THEN  (CASE  WHEN         \n" + "     (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END)='地方政府债'   THEN '是'\n" + "     WHEN  P1.SECURITY_NAME LIKE '%铁道%'  THEN  '是'\n" + "     WHEN  DECODE(P1.SECURITY_NAME,'19华集01','C',\n" + "     case when T8.RATINGTYPE='02' then DECODE(T8.RATING,\n" + "     '01','AAA+','02','AAA','03','AAA-','04','AA+','05','AA','06','AA-','07','A+','08','A','09','A-','10','A-1','11','A-2','12','A-3','13','BBB+','14','BBB',\n" + "     '15','BBB-','16','BB+','17','BB','18','BB-','19','B+','20','B','21','B-','22','CCC+','23','CCC','24','CCC-','25','CC+','26','CC','27','CC-','28','C+',\n" + "     '29','C','30','C-','31','D','0') end) LIKE 'AA%'  THEN  (CASE WHEN (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END) LIKE '%非金融企业%'  THEN '是'  ELSE '否' END)\n" + "     ELSE '否'\n" + "     END)  ELSE  T9.LV2A_HQLA  END                                AS CNFRM_2A_LVL_DEFN                      --符合2A级HQLA定义\n" + "   ,CASE  WHEN  T9.LV2B_HQLA IS NULL  THEN (CASE WHEN           \n" + "     (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END) LIKE '%非金融企业债%'  THEN  (CASE WHEN DECODE(P1.SECURITY_NAME,'19华集01','C',\n" + "     case when T8.RATINGTYPE='02' then DECODE(T8.RATING,\n" + "     '01','AAA+','02','AAA','03','AAA-','04','AA+','05','AA','06','AA-','07','A+','08','A','09','A-','10','A-1','11','A-2','12','A-3','13','BBB+','14','BBB',\n" + "     '15','BBB-','16','BB+','17','BB','18','BB-','19','B+','20','B','21','B-','22','CCC+','23','CCC','24','CCC-','25','CC+','26','CC','27','CC-','28','C+',\n" + "     '29','C','30','C-','31','D','0') end) IN('A+','A','A-','BBB+','BBB','BBB-')   THEN '是'  ELSE '否'  END)\n" + "     ELSE  '否'\n" + "     END)  ELSE  T9.LV2B_HQLA  END                                AS CNFRM_2B_LVL_DEFN                      --符合2B级HQLA定义\n" + "   ,CASE  WHEN  T9.IOIN_BLNG_LRG_MINOR_MICRO_SCOP IS  NULL   THEN  (CASE WHEN (\n" + "     CASE WHEN P1.PORTFOLIO_NAME LIKE '%分行%' THEN 1 ELSE 0 END +\n" + "     CASE WHEN (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END) LIKE  '%非金融企业%' THEN 1 ELSE 0 END +\n" + "     CASE WHEN (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END) LIKE  '%商业性金融债%' THEN 1 ELSE 0 END +\n" + "     CASE WHEN (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END) LIKE  '%外国债券%' THEN 1 ELSE 0 END +\n" + "     CASE WHEN (CASE WHEN trim(substring(P5.ITNAME,instr(P5.ITNAME,'：')+1))='项目收益债券'\n" + "     THEN (case when P1.BOND_CODE like '%SS%' THEN  '非金融企业债券-公司债'\n" + "     ELSE '非金融企业债券-企业债' END )\n" + "     ELSE DECODE(P1.BOND_TYPE,'1','国债','4','非金融企业债券-企业债','5','央票','6','非金融企业债券-企业债务融资工具','61','商业性金融债'\n" + "     ,'7','商业性金融债','8','政策性金融债','9','商业性金融债','C6','商业性金融债','C5','商业性金融债','C4','商业性金融债','C3','商业性金融债'\n" + "     ,'C2','商业性金融债','C1','商业性金融债','D','非金融企业债券-企业债','E','非金融企业债券-公司债','F','外国债券','FL','外国债券','FG','外国债券'\n" + "     ,'G','非金融企业债券-企业债务融资工具','H','非金融企业债券-企业债务融资工具','I','非金融企业债券-公司债','J','非金融企业债券-企业债务融资工具','K','非金融企业债券-企业债务融资工具','L1','资产支持证券-资产支持票据'\n" + "     ,'L','资产支持证券','M','地方政府债','N','非金融企业债券-企业债务融资工具','O','非金融企业债券-企业债务融资工具','P','非金融企业债券-企业债务融资工具','Q','政府机构债券'\n" + "     ,'U','商业性金融债','V','非金融企业债券-公司债','W','同业存单','X','商业性金融债','Y','商业性金融债'\n" + "     ) END) LIKE  '%资产支持证券%' THEN 1 ELSE 0 END)>0\n" + "     THEN '是' ELSE '否' END)  ELSE  T9.IOIN_BLNG_LRG_MINOR_MICRO_SCOP  END  AS IOIN_BLNG_LRG_MINOR_MICRO_SCOP         --是否属于大中小微范围\n" + "   ";
//        String compsrr = zstdCompressToBase64(str, null);
//        System.out.println(zstdDecompressFromBase64(compsrr, null));
//        System.out.println(str.length());
//        System.out.println(compsrr.length());
//    }

}

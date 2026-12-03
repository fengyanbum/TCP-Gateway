package Util;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Bean处理类
 */
public class BeanTools {

    public static int FIELD = 0;
    public static int FIELD_NAME = 1;
    public static int GET_NAME = 2;
    public static int SET_NAME = 3;

    public static int OLD = 0;
    public static int NEW = 1;

    /**
     * 比对2个bean对象的值是否一致
     *
     * @param oldBean   旧Bean
     * @param newBean   新Bean
     * @param skipFiled 忽略字段
     * @return 差异Map
     * @throws NoSuchMethodException
     * @throws InvocationTargetException
     * @throws InstantiationException
     * @throws IllegalAccessException
     */
    public static <T> Map<String, Map<Integer, ?>> getBeanDiff(T oldBean, T newBean, Set<String> skipFiled) throws NoSuchMethodException, InvocationTargetException, InstantiationException, IllegalAccessException {
        Map<String, Map<Integer, ?>> diffFieldMap = new HashMap<>();

        if (oldBean.getClass() != newBean.getClass()) {
            return null;
        }
        Map<Integer, Map<String, ?>> beanFiledOperator = getBeanFiledOperator(oldBean);
        Map<String, ?> getterMap = beanFiledOperator.get(GET_NAME);

        Class<?> clazz = oldBean.getClass();

        Field[] fields = clazz.getDeclaredFields();
        for (Map.Entry<String, ?> e : getterMap.entrySet()) {
            String fieldName = e.getKey();
            if (!skipFiled.isEmpty() && skipFiled.contains(fieldName)) {
                continue;
            }
            Method getter = (Method) getterMap.get(fieldName);
            Object oldValue = getter.invoke(oldBean);
            Object newValue = getter.invoke(newBean);
            if (!Objects.equals(oldValue, newValue)) {
                Map<Integer, Object> diffFiledValue = new HashMap<>();
                diffFiledValue.put(OLD, oldValue);
                diffFiledValue.put(NEW, newValue);
                diffFieldMap.put(fieldName, diffFiledValue);
            }
        }
        if (diffFieldMap.isEmpty()) {
            return null;
        }
        return diffFieldMap;
    }


    /**
     * 通过反射将子类实例的父类属性复制到父类实例中
     * 绕开get set方法直接复制变量的值
     *
     * @param bean 子类实例（如 abcBean）
     * @return 复制后的父类实例
     */
    public static <T, P> P copySon2ParentProperties(T bean) throws ReflectiveOperationException {
        // 1. 校验子类实例非 null
        if (bean == null) {
            throw new IllegalArgumentException("子类实例不能为 null");
        }

        // 2. 获取子类的 Class 和直接父类的 Class（单级继承）
        Class<?> sonClass = bean.getClass();
        Class<?> parentClass = sonClass.getSuperclass();

        // 3. 校验父类存在（排除 Object 或无父类的情况）
        if (parentClass == null || parentClass == Object.class) {
            throw new IllegalStateException(sonClass.getName() + " 没有有效父类（或父类是 Object）");
        }

        // 4. 创建父类实例（调用无参构造器）
        P parent;
        try {
            // public 无参构造器
            Constructor<?> constructor = parentClass.getConstructor();
            parent = (P) constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            // 私有无参构造器：强制访问
            Constructor<?> declaredConstructor = parentClass.getDeclaredConstructor();
            declaredConstructor.setAccessible(true);
            parent = (P) declaredConstructor.newInstance();
        }

        // 绕开 get set方法直接赋值
        // 2. 遍历父类的所有属性（仅处理父类定义的属性）
        for (Field parentField : parentClass.getDeclaredFields()) {
            parentField.setAccessible(true); // 突破private访问限制
            // 3. 读取子类对象中该属性的原始值（绕开get方法）
            Object value = parentField.get(bean);
            // 4. 给纯父类对象赋值（调用父类原生的属性赋值，绕开set方法）
            parentField.set(parent, value);
        }
        return parent;
    }

    public static <T> T copyParent2SonProperties(Object parentBean, Class<T> sonClass) throws ReflectiveOperationException {
        // 1. 校验父类实例非 null
        if (parentBean == null) {
            throw new IllegalArgumentException("父类实例不能为 null");
        }

        // 1. 创建子类实例（无参构造）
        T sonBean = sonClass.getDeclaredConstructor().newInstance();

        // 2. 获取父类的所有属性（仅父类定义的属性）
        Class<?> parentClass = parentBean.getClass();
        Field[] parentFields = parentClass.getDeclaredFields();


        // 3. 遍历父类属性，拷贝值到子类
        for (Field parentField : parentFields) {
            parentField.setAccessible(true); // 突破private限制
            // 读取父类对象的属性值
            Object value = parentField.get(parentBean);
            // 给子类对象的对应属性赋值（子类继承了父类的属性）
            parentField.set(sonBean, value);
        }

        return sonBean;
    }


    /**
     * 后去Bean操作get set方法对象
     *
     * @param bean
     * @param <T>
     * @return
     */
    public static <T> Map<Integer, Map<String, ?>> getBeanFiledOperator(T bean) {
        Map<Integer, Map<String, ?>> operator = new HashMap<>();
        Class<?> clazz = bean.getClass();

        Map<String, String> fieldNameList = new HashMap<>();
        Map<String, String> fieldUpperName = new HashMap<>();
        Map<String, Field> fieldMap = new HashMap<>();

        Map<String, Method> getMethodMap = new HashMap<>();
        Map<String, Method> setMethodMap = new HashMap<>();

        // 将字段都转成大写进行判断，避免get set对应错误
        Field[] fields = clazz.getDeclaredFields();
        for (Field field : fields) {
            String fieldName = field.getName();
            fieldNameList.put(fieldName, fieldName.toUpperCase());
            fieldUpperName.put(fieldName.toUpperCase(), fieldName);
            fieldMap.put(fieldName, field);
        }

//        Set<String> methodNameSet = new HashSet<>();
        Method[] methods = clazz.getMethods();
        for (Method method : methods) {
            String methodName = method.getName();
            String fieldName = "";
            String methodType = "";
            ArrayList<String> methodList = null;
            // 判断并去除 "get" 前缀
            if (methodName.startsWith("get") && methodName.length() > 3) {
                fieldName = methodName.substring(3).toUpperCase();
                methodType = "get";
            }
            // 判断并去除 "set" 前缀
            else if (methodName.startsWith("set") && methodName.length() > 3) {
                fieldName = methodName.substring(3).toUpperCase();
                methodType = "set";
            }
            // 判断并去除 "is" 前缀
            else if (methodName.startsWith("is") && methodName.length() > 2) {
                fieldName = methodName.substring(2).toUpperCase();
                methodType = "get";
            }

            if (fieldUpperName.containsKey(fieldName)) {
                if (methodType.equals("get")) {
                    getMethodMap.put(fieldUpperName.get(fieldName), method);
                }
                if (methodType.equals("set")) {
                    // 条件2：方法参数个数为 1（setter 方法通常只有一个参数）
                    Parameter[] parameters = method.getParameters();
                    if (parameters.length != 1) {
                        continue;
                    }
                    // 条件3：参数类型与 Field 类型完全一致
                    Class<?> paramType = parameters[0].getType();
                    Class<?> fieldType = fieldMap.get(fieldName).getType();
                    if (paramType.equals(fieldType)) {
                        setMethodMap.put(fieldUpperName.get(fieldName), method);
                    }
                }
            }
        }
        operator.put(FIELD, fieldMap);
        operator.put(FIELD_NAME, fieldNameList);
        operator.put(GET_NAME, getMethodMap);
        operator.put(SET_NAME, setMethodMap);
        return operator;
    }
}

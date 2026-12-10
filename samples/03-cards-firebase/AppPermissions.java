// Sample from the first version of Shabakti, a network-card distribution app (native Android, Java)
// by Reem Mansour. The permission catalog: 75 permission keys in 16 groups, defined in code. An admin
// builds custom roles from these keys in the app; the role is stored in Firestore and the same keys
// are checked by firestore.rules (hasPerm). Trimmed to a few groups; Arabic labels kept as in the app.
package model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class AppPermissions {

    private AppPermissions() {}

    public static final class Perm {
        public final String key;     // e.g. USERS_VIEW
        public final String label;   // label shown on the Roles screen

        public Perm(String key, String label) {
            this.key = key;
            this.label = label;
        }
    }

    public static final class Group {
        public final String title;
        public final List<Perm> perms;

        public Group(String title, List<Perm> perms) {
            this.title = title;
            this.perms = perms;
        }
    }

    public static List<Group> allGroups() {
        List<Group> groups = new ArrayList<>();

        groups.add(new Group("المستخدمين", Arrays.asList(
                new Perm("USERS_VIEW", "قائمة المستخدمين"),
                new Perm("USERS_ADD", "إضافة مستخدم"),
                new Perm("USERS_EDIT", "تعديل مستخدم"),
                new Perm("USERS_RESET_PASSWORD", "إعادة تعيين كلمة مرور المستخدم"),
                new Perm("USERS_PREVIEW", "معاينة التطبيق كمستخدم"),
                new Perm("USERS_DELETE", "حذف مستخدم")
        )));

        groups.add(new Group("دفعات الموزعين", Arrays.asList(
                new Perm("CARD_BATCH_VIEW", "عرض دفعات الموزعين"),
                new Perm("CARD_BATCH_ADD", "إضافة دفعة للموزع"),
                new Perm("CARD_BATCH_PAY", "تسديد دفعات الموزعين"),
                new Perm("CARD_BATCH_VIEW_AREA", "عرض دفعات منطقتي (مؤكدة فقط)"),
                new Perm("CARD_BATCH_EDIT", "تعديل دفعة الموزع"),
                new Perm("CARD_BATCH_DELETE", "حذف دفعة الموزع"),
                new Perm("CARD_BATCH_CONFIRM", "تأكيد/رفض دفعة (أدمن)"),
                new Perm("CARD_BATCH_EDIT_PRICE", "تعديل سعر البطاقة لهذه الدفعة فقط")
        )));

        groups.add(new Group("كميات البطاقات", Arrays.asList(
                new Perm("CARD_STOCK_VIEW", "عرض كميات البطاقات"),
                new Perm("CARD_STOCK_ADD", "إضافة كمية بطاقات"),
                new Perm("CARD_STOCK_EDIT", "تعديل كمية بطاقات"),
                new Perm("CARD_STOCK_DELETE", "حذف كمية بطاقات"),
                new Perm("CARD_STOCK_REQUEST_CREATE", "طلب تزويد بطاقات"),
                new Perm("CARD_STOCK_REQUEST_VIEW_OWN", "عرض طلباتي"),
                new Perm("CARD_STOCK_REQUEST_MANAGE", "إدارة طلبات التزويد")
        )));

        groups.add(new Group("المهام", Arrays.asList(
                new Perm("TASKS_VIEW", "عرض المهام (مهامي فقط)"),
                new Perm("TASKS_VIEW_TEAM", "عرض مهام الفريق (ضمن منطقتي)"),
                new Perm("TASKS_VIEW_ALL", "عرض كل المهام (كل المناطق)"),
                new Perm("TASKS_ADD", "إضافة مهمة"),
                new Perm("TASKS_EDIT", "تعديل مهمة"),
                new Perm("TASKS_DELETE", "حذف مهمة")
        )));

        groups.add(new Group("سجل النشاط", Arrays.asList(
                new Perm("LOGS_VIEW", "عرض سجل النشاط"),
                new Perm("LOGS_DELETE", "حذف النشاط")
        )));

        groups.add(new Group("النطاق", Arrays.asList(
                new Perm("SCOPE_ALL", "تجاوز فلترة المنطقة (كل المناطق)")
        )));

        // ... roles, areas, sections, discounts, distributors, payments, expenses,
        //     settings, summaries and screen-visibility groups omitted

        return Collections.unmodifiableList(groups);
    }
}

import Link from "next/link";
import { getDict } from "@/lib/i18n/server";
import { PingLogo } from "@/components/brand/logo";

export const metadata = { title: "Privacy" };

export default async function Privacy() {
  const d = await getDict();
  const ar = d.meta.locale === "ar";
  return (
    <main className="mx-auto max-w-2xl space-y-4 px-5 py-10 leading-relaxed">
      <Link href="/"><PingLogo /></Link>
      <h1 className="text-3xl font-extrabold">{d.landing.privacy}</h1>
      {ar ? (
        <>
          <p>يعالج PING بيانات عملاء المنشآت المشتركة (الاسم ورقم الجوال اختياريًا) نيابةً عن المنشأة وبغرض إدارة دور العميل في قائمة الانتظار فقط، وفق نظام حماية البيانات الشخصية في المملكة العربية السعودية.</p>
          <p>يمكن الانضمام إلى قائمة الانتظار دون أي بيانات شخصية. عند إدخال الاسم أو الرقم يُطلب الموافقة صراحةً، وتُحذف هذه البيانات تلقائيًا بعد المدة التي تحددها المنشأة، مع الاحتفاظ بإحصاءات لا تحدد الهوية.</p>
          <p>لا يُستخدم رقم الجوال إلا لإرسال رابط الانتظار أو تنبيه الدور. لطلب حذف بياناتك تواصل مع المنشأة التي سجلت لديها.</p>
        </>
      ) : (
        <>
          <p>PING processes customer data (optional name and mobile number) on behalf of subscribing businesses, solely to manage the customer&apos;s place in a waiting queue, in line with the Saudi Personal Data Protection Law (PDPL).</p>
          <p>Joining a queue requires no personal data. When a name or number is provided, explicit consent is requested, and the data is deleted automatically after the retention period set by the business; only non-identifying statistics are kept.</p>
          <p>Mobile numbers are used only to send the waiting link or the your-turn notification. To request deletion of your data, contact the business you registered with.</p>
        </>
      )}
    </main>
  );
}

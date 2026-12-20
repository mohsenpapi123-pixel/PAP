package com.pap.clothing

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val black=Color(0xFF111111)
private val gold=Color(0xFFD6AE55)
private val muted=Color(0xFF77736B)

data class Item(val name:String,val size:String,val shade:String,val price:Long,val stock:Int)
data class Customer(val name:String,val phone:String,val address:String,val identity:String,val note:String)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{PapApp()}}
}

@Composable fun PapApp(){
 var page by remember{mutableStateOf("خانه")}
 val stockItems= remember { mutableStateListOf(
  Item("تی‌شرت ساده","L","مشکی",450000,18),
  Item("هودی اسپرت","XL","کرم",1250000,7),
  Item("شلوار جین","32","آبی",980000,12),
  Item("مانتو کتی","38","ذغالی",1850000,5)
 ) }
 val customers= remember { mutableStateListOf<Customer>() }
 var sales by remember{mutableLongStateOf(0L)}
 var count by remember{mutableIntStateOf(0)}
 CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
  MaterialTheme(colorScheme=lightColorScheme(primary=black,secondary=gold)){
   Scaffold(
    containerColor=Color(0xFFF6F4EF),
    topBar={Row(Modifier.fillMaxWidth().background(black).padding(18.dp),horizontalArrangement=Arrangement.SpaceBetween){
     Column{Text("پوشاک پاپ",color=gold,fontSize=22.sp,fontWeight=FontWeight.Bold);Text("مدیریت فروشگاه",color=Color.White,fontSize=11.sp)}
     Text("PAP",color=Color.White)
    }},
    bottomBar={
     NavigationBar{
      listOf("خانه" to Icons.Default.Home,"فاکتور" to Icons.Default.ReceiptLong,"انبار" to Icons.Default.Inventory2,"مشتریان" to Icons.Default.People,"گزارش" to Icons.Default.BarChart).forEach{(n,i)->
       NavigationBarItem(selected=page==n,onClick={page=n},icon={Icon(i,n)},label={Text(n)})
      }
     }
    }
   ){pad->
    Column(Modifier.padding(pad).fillMaxSize()){
     when(page){
      "خانه"->LazyColumn(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
       item{Text("سلام، وقت بخیر 👋",fontSize=22.sp,fontWeight=FontWeight.Bold);Text("خلاصه وضعیت فروشگاه",color=muted)}
       item{Card(colors=CardDefaults.cardColors(containerColor=black)){Column(Modifier.fillMaxWidth().padding(20.dp)){Text("فروش ثبت‌شده",color=Color.LightGray);Text("$sales تومان",color=gold,fontSize=28.sp,fontWeight=FontWeight.Bold)}}}
       item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Metric("فاکتورهای این نشست",count.toString(),Modifier.weight(1f));Metric("تعداد مشتریان",customers.size.toString(),Modifier.weight(1f))}}
       item{Action("صدور فاکتور",Icons.Default.AddShoppingCart){page="فاکتور"}}
       item{Action("مدیریت مشتریان",Icons.Default.People){page="مشتریان"}}
       item{Action("مدیریت انبار",Icons.Default.Inventory2){page="انبار"}}
       item{Action("گزارش فروش",Icons.Default.BarChart){page="گزارش"}}
       item{Text("نسخه اولیه؛ اطلاعات فعلاً در حافظه نشست نگهداری می‌شوند.",color=muted,fontSize=11.sp)}
      }
      "انبار"->Column(Modifier.padding(16.dp)){
       Text("انبار پوشاک",fontSize=22.sp,fontWeight=FontWeight.Bold)
       LazyColumn{items(stockItems.toList()){p->Card(Modifier.fillMaxWidth().padding(vertical=5.dp)){Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("${p.name}",fontWeight=FontWeight.Bold);Text("${p.shade} • سایز ${p.size} • ${p.price} تومان",color=muted,fontSize=12.sp)};Text("${p.stock} عدد",fontWeight=FontWeight.Bold)}}}}
      }
      "فاکتور"->Invoice(stockItems,customers){total->sales+=total;count++;page="خانه"}
      "مشتریان"->CustomerDirectory(customers)
      "گزارش"->Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
       Text("گزارش فروش",fontSize=22.sp,fontWeight=FontWeight.Bold)
       Metric("مجموع فروش","$sales تومان",Modifier.fillMaxWidth())
       Metric("تعداد فاکتور",count.toString(),Modifier.fillMaxWidth())
       Text("گزارش سود و زیان در نسخه بعدی اضافه می‌شود.",color=muted)
      }
     }
    }
   }
  }
 }
}

@Composable fun Metric(title:String,value:String,modifier:Modifier=Modifier){
 Card(modifier){Column(Modifier.padding(16.dp)){Text(title,color=muted,fontSize=12.sp);Text(value,fontSize=21.sp,fontWeight=FontWeight.Bold)}}
}

@Composable fun Action(label:String,icon:androidx.compose.ui.graphics.vector.ImageVector,onClick:()->Unit){
 Card(Modifier.fillMaxWidth().clickable{onClick()}){
  Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=gold);Spacer(Modifier.width(12.dp));Text(label,fontWeight=FontWeight.SemiBold)}
 }
}

@Composable fun CustomerDirectory(customers:MutableList<Customer>){
 var name by remember{mutableStateOf("")}
 var phone by remember{mutableStateOf("")}
 var address by remember{mutableStateOf("")}
 var identity by remember{mutableStateOf("")}
 var note by remember{mutableStateOf("")}
 Column(Modifier.fillMaxSize().padding(16.dp)){
  Text("مدیریت مشتریان",fontSize=22.sp,fontWeight=FontWeight.Bold)
  Text("اطلاعات مشتری را یک‌بار ثبت کن تا در فاکتورهای بعدی انتخابش کنی.",color=muted,fontSize=12.sp)
  Spacer(Modifier.height(10.dp))
  OutlinedTextField(name,{name=it},Modifier.fillMaxWidth(),label={Text("نام و نام خانوادگی")},singleLine=true)
  OutlinedTextField(phone,{phone=it},Modifier.fillMaxWidth(),label={Text("شماره موبایل")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone),singleLine=true)
  OutlinedTextField(address,{address=it},Modifier.fillMaxWidth(),label={Text("آدرس")})
  OutlinedTextField(identity,{identity=it},Modifier.fillMaxWidth(),label={Text("کد ملی / شناسه (اختیاری)")},singleLine=true)
  OutlinedTextField(note,{note=it},Modifier.fillMaxWidth(),label={Text("توضیحات (اختیاری)")},singleLine=true)
  Button(
   onClick={customers.add(Customer(name.trim(),phone.trim(),address.trim(),identity.trim(),note.trim()));name="";phone="";address="";identity="";note=""},
   enabled=name.isNotBlank()&&phone.isNotBlank(),
   modifier=Modifier.fillMaxWidth(),
   colors=ButtonDefaults.buttonColors(containerColor=black)
  ){Text("ثبت مشتری",color=gold)}
  Spacer(Modifier.height(12.dp))
  Text("فهرست مشتریان (${customers.size})",fontWeight=FontWeight.Bold)
  LazyColumn{
   items(customers){c->
    Card(Modifier.fillMaxWidth().padding(vertical=4.dp)){
     Column(Modifier.padding(12.dp)){
      Text(c.name,fontWeight=FontWeight.Bold)
      Text(c.phone,color=gold)
      if(c.address.isNotBlank())Text(c.address,color=muted,fontSize=12.sp)
      if(c.identity.isNotBlank())Text("شناسه: ${c.identity}",color=muted,fontSize=11.sp)
      if(c.note.isNotBlank())Text(c.note,color=muted,fontSize=11.sp)
     }
    }
   }
  }
 }
}

@Composable fun PapInvoiceLetterhead(){
 Card(
  modifier=Modifier.fillMaxWidth(),
  colors=CardDefaults.cardColors(containerColor=black),
  shape=MaterialTheme.shapes.large
 ){
  Row(
   Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=18.dp),
   verticalAlignment=Alignment.CenterVertically,
   horizontalArrangement=Arrangement.SpaceBetween
  ){
   Column(horizontalAlignment=Alignment.Start){
    Text("PAP",color=gold,fontSize=30.sp,fontWeight=FontWeight.Black,letterSpacing=3.sp)
    Text("CLOTHING",color=Color.White,fontSize=9.sp,fontWeight=FontWeight.Medium,letterSpacing=2.sp)
   }
   Column(horizontalAlignment=Alignment.End){
    Text("پوشاک پاپ",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
    Text("استایل خاص، انتخاب خاص",color=gold,fontSize=11.sp)
   }
  }
  Box(Modifier.fillMaxWidth().height(3.dp).background(gold))
 }
}

@Composable fun Invoice(products:List<Item>,customers:List<Customer>,done:(Long)->Unit){
 val qty=remember{mutableStateMapOf<String,Int>()}
 var showCustomers by remember{mutableStateOf(false)}
 var selectedCustomer by remember{mutableStateOf<Customer?>(null)}
 val total=products.sumOf{(qty[it.name]?:0)*it.price}
 Column(Modifier.fillMaxSize().padding(16.dp)){
  PapInvoiceLetterhead()
  Row(Modifier.fillMaxWidth().padding(top=12.dp,bottom=4.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
   Text("فاکتور فروش",fontSize=21.sp,fontWeight=FontWeight.Bold)
   Text("PAP  •  فروشگاه پوشاک",color=muted,fontSize=11.sp)
  }
  Card(Modifier.fillMaxWidth().padding(vertical=8.dp)){
   Column(Modifier.padding(12.dp)){
    Text("مشخصات خریدار",fontWeight=FontWeight.Bold)
    if(selectedCustomer==null)Text("هنوز مشتری انتخاب نشده است.",color=muted,fontSize=12.sp)
    else{
     Text(selectedCustomer!!.name,fontWeight=FontWeight.SemiBold)
     Text(selectedCustomer!!.phone,color=gold)
     if(selectedCustomer!!.address.isNotBlank())Text(selectedCustomer!!.address,color=muted,fontSize=12.sp)
    }
    TextButton(onClick={showCustomers=!showCustomers}){Text(if(showCustomers)"بستن فهرست" else "انتخاب از فهرست مشتریان")}
    if(showCustomers){
     if(customers.isEmpty())Text("هنوز مشتری ثبت نشده؛ ابتدا از بخش مشتریان، مشتری جدید اضافه کن.",color=muted,fontSize=12.sp)
     customers.forEach{c->
      Row(Modifier.fillMaxWidth().clickable{selectedCustomer=c;showCustomers=false}.padding(vertical=8.dp),horizontalArrangement=Arrangement.SpaceBetween){
       Text(c.name,fontWeight=FontWeight.Medium)
       Text(c.phone,color=muted,fontSize=12.sp)
      }
      HorizontalDivider()
     }
    }
   }
  }
  Text("انتخاب کالا",fontWeight=FontWeight.Bold)
  LazyColumn(Modifier.weight(1f)){
   items(products){p->
    Card(Modifier.fillMaxWidth().padding(vertical=5.dp)){
     Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically){
      Column(Modifier.weight(1f)){Text(p.name,fontWeight=FontWeight.Bold);Text("${p.price} تومان | موجودی ${p.stock}",color=muted,fontSize=11.sp)}
      IconButton(onClick={if((qty[p.name]?:0)>0)qty[p.name]=(qty[p.name]?:0)-1}){Icon(Icons.Default.Remove,null)}
      Text((qty[p.name]?:0).toString())
      IconButton(onClick={if((qty[p.name]?:0)<p.stock)qty[p.name]=(qty[p.name]?:0)+1}){Icon(Icons.Default.Add,null)}
     }
    }
   }
  }
  Card(colors=CardDefaults.cardColors(containerColor=black)){
   Column(Modifier.padding(14.dp)){
    Text("جمع فاکتور: $total تومان",color=gold,fontWeight=FontWeight.Bold)
    Button(onClick={done(total)},enabled=total>0,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=gold,contentColor=black)){Text("ثبت فروش آزمایشی")}
   }
  }
 }
}

import { useState } from "react";
import { View, Text, StyleSheet, ScrollView, Pressable, TextInput, Image, Alert, Share } from "react-native";
import * as ImagePicker from "expo-image-picker";
import { Ionicons } from "@expo/vector-icons";

const ink = "#101827";
const muted = "#6B7280";
const purple = "#6655E8";
type Channel = "WhatsApp" | "Instagram" | "Facebook" | "YouTube";
const channels: { name: Channel; icon: keyof typeof Ionicons.glyphMap }[] = [
  { name: "WhatsApp", icon: "logo-whatsapp" },
  { name: "Instagram", icon: "logo-instagram" },
  { name: "Facebook", icon: "logo-facebook" },
  { name: "YouTube", icon: "logo-youtube" }
];

export default function HomeScreen() {
  const [photo, setPhoto] = useState<string | null>(null);
  const [product, setProduct] = useState("");
  const [price, setPrice] = useState("");
  const [offer, setOffer] = useState("");
  const [language, setLanguage] = useState("Hinglish");
  const [selected, setSelected] = useState<Channel[]>(["WhatsApp", "Instagram"]);
  const [generated, setGenerated] = useState(false);
  const choosePhoto = async () => {
    const permission = await ImagePicker.requestMediaLibraryPermissionsAsync();
    if (!permission.granted) { Alert.alert("Permission required", "Please allow photo library access to select a product photo."); return; }
    const result = await ImagePicker.launchImageLibraryAsync({ mediaTypes: ["images"], quality: 0.9 });
    if (!result.canceled) setPhoto(result.assets[0].uri);
  };
  const toggleChannel = (channel: Channel) => setSelected(current => current.includes(channel) ? current.filter(x => x !== channel) : [...current, channel]);
  const generateDraft = () => {
    if (!product.trim()) { Alert.alert("Product name required", "Enter a product name to prepare your campaign."); return; }
    if (!selected.length) { Alert.alert("Choose a platform", "Select at least one platform."); return; }
    setGenerated(true);
  };
  const caption = `✨ ${product} — quality that speaks for itself!\n${offer ? "🎉 " + offer + "\n" : ""}${price ? "Price: " + price + "\n" : ""}Order now. DM us for details!\n\n#NewArrival #ShopLocal #DukaanPost`;
  return <View style={styles.page}>
    <View style={styles.topbar}>
      <View style={styles.brandMark}><Ionicons name="storefront" size={22} color="#FFFFFF" /></View>
      <View style={{ flex: 1 }}><Text style={styles.brand}>DukaanPost</Text><Text style={styles.tagline}>Aapke business ka AI marketing partner</Text></View>
      <View style={styles.credit}><Ionicons name="sparkles" color="#F8C65B" size={14}/><Text style={styles.creditText}>Free</Text></View>
    </View>
    <ScrollView contentContainerStyle={styles.content} showsVerticalScrollIndicator={false}>
      <View style={styles.hero}><Text style={styles.eyebrow}>YOUR BUSINESS, EVERYWHERE</Text><Text style={styles.heroTitle}>One Input.{"\n"}All Platforms.</Text><Text style={styles.heroSub}>Create promotional content for your shop in minutes.</Text><View style={styles.heroOrb}><Ionicons name="paper-plane" size={34} color="#FFFFFF" /></View></View>
      <View style={styles.sectionHeading}><Text style={styles.sectionTitle}>Create a campaign</Text><Text style={styles.step}>01 / 03</Text></View>
      <Pressable style={styles.upload} onPress={choosePhoto}>
        {photo ? <Image source={{ uri: photo }} style={styles.preview} /> : <View style={styles.uploadIcon}><Ionicons name="cloud-upload-outline" size={25} color={purple}/></View>}
        <View style={{ flex: 1 }}><Text style={styles.uploadTitle}>{photo ? "Product photo selected" : "Add product photo"}</Text><Text style={styles.helper}>{photo ? "Tap to change image" : "Choose a clear photo from your gallery"}</Text></View>
        <Ionicons name="add-circle" size={25} color={purple}/>
      </Pressable>
      <View style={styles.card}>
        <Text style={styles.fieldLabel}>PRODUCT NAME <Text style={styles.required}>*</Text></Text>
        <TextInput value={product} onChangeText={v => {setProduct(v);setGenerated(false);}} placeholder="e.g. Premium cotton shirt" placeholderTextColor="#9CA3AF" style={styles.input}/>
        <Text style={styles.fieldLabel}>PRICE (OPTIONAL)</Text>
        <TextInput value={price} onChangeText={setPrice} placeholder="e.g. ₹599" placeholderTextColor="#9CA3AF" style={styles.input}/>
        <Text style={styles.fieldLabel}>OFFER / KEY DETAILS</Text>
        <TextInput value={offer} onChangeText={setOffer} placeholder="e.g. Buy 2, get 10% off" placeholderTextColor="#9CA3AF" style={[styles.input, styles.multiline]} multiline/>
        <Text style={styles.fieldLabel}>CONTENT LANGUAGE</Text>
        <View style={styles.languageRow}>{["Hinglish", "Hindi", "English"].map(item => <Pressable key={item} onPress={() => setLanguage(item)} style={[styles.language, language === item && styles.languageActive]}><Text style={[styles.languageText, language === item && styles.languageTextActive]}>{item}</Text></Pressable>)}</View>
      </View>
      <View style={styles.sectionHeading}><Text style={styles.sectionTitle}>Choose platforms</Text><Text style={styles.helper}>Select one or more</Text></View>
      <View style={styles.channels}>{channels.map(ch => { const active = selected.includes(ch.name); return <Pressable key={ch.name} onPress={() => toggleChannel(ch.name)} style={[styles.channel, active && styles.channelActive]}><Ionicons name={ch.icon} size={21} color={active ? purple : "#7B8494"}/><Text style={[styles.channelText, active && styles.channelTextActive]}>{ch.name}</Text><Ionicons name={active ? "checkmark-circle" : "ellipse-outline"} size={17} color={active ? purple : "#C4CAD4"}/></Pressable>; })}</View>
      <Pressable style={styles.generate} onPress={generateDraft}><Ionicons name="sparkles" size={19} color="#FFFFFF"/><Text style={styles.generateText}>Create my campaign</Text><Ionicons name="arrow-forward" size={18} color="#FFFFFF"/></Pressable>
      {generated && <View style={styles.resultCard}><View style={styles.resultHeader}><View><Text style={styles.resultEyebrow}>CAMPAIGN DRAFT · SAMPLE</Text><Text style={styles.resultTitle}>Your copy is ready</Text></View><Ionicons name="checkmark-circle" size={25} color="#16A36A"/></View><Text style={styles.resultCaption}>{caption}</Text><Text style={styles.resultNote}>Prepared for: {selected.join(" • ")} · {language}. This is a local sample draft, not AI-generated content.</Text><Pressable style={styles.copyButton} onPress={() => Share.share({ message: caption })}><Ionicons name="share-social-outline" size={17} color={purple}/><Text style={styles.copyText}>Share campaign text</Text></Pressable></View>}
      <Text style={styles.footer}>Made for India's retailers & wholesalers</Text>
    </ScrollView>
  </View>;
}
const styles = StyleSheet.create({
  page:{flex:1,backgroundColor:"#F4F6FA"}, topbar:{backgroundColor:ink,paddingHorizontal:20,paddingTop:52,paddingBottom:18,flexDirection:"row",alignItems:"center",gap:12},
  brandMark:{width:42,height:42,borderRadius:14,backgroundColor:purple,alignItems:"center",justifyContent:"center"},brand:{color:"#FFFFFF",fontSize:20,fontWeight:"800",letterSpacing:-0.4},tagline:{color:"#B7C0D0",fontSize:10,marginTop:2},
  credit:{flexDirection:"row",gap:5,alignItems:"center",backgroundColor:"#263249",paddingHorizontal:10,paddingVertical:7,borderRadius:20},creditText:{color:"#FFFFFF",fontSize:11,fontWeight:"700"},
  content:{padding:18,paddingBottom:40},hero:{backgroundColor:ink,borderRadius:23,padding:22,marginBottom:24,overflow:"hidden",minHeight:174},eyebrow:{color:"#B7AFFF",fontSize:9,fontWeight:"800",letterSpacing:1.5},
  heroTitle:{color:"#FFFFFF",fontSize:32,fontWeight:"900",lineHeight:36,marginTop:9,letterSpacing:-1},heroSub:{color:"#C5CDDA",fontSize:12,marginTop:8,maxWidth:"75%",lineHeight:18},
  heroOrb:{position:"absolute",right:22,top:52,width:64,height:64,borderRadius:22,backgroundColor:"#6655E8",alignItems:"center",justifyContent:"center",transform:[{rotate:"-12deg"}]},
  sectionHeading:{flexDirection:"row",alignItems:"center",justifyContent:"space-between",marginBottom:12,marginTop:4},sectionTitle:{color:ink,fontSize:17,fontWeight:"800"},step:{color:purple,fontSize:10,fontWeight:"800"},
  upload:{backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E6E9F0",borderStyle:"dashed",borderRadius:16,padding:13,flexDirection:"row",alignItems:"center",gap:12,marginBottom:13},
  uploadIcon:{width:44,height:44,borderRadius:13,backgroundColor:"#F0EEFF",alignItems:"center",justifyContent:"center"},preview:{width:48,height:48,borderRadius:12,resizeMode:"cover"},uploadTitle:{color:ink,fontWeight:"700",fontSize:13},helper:{color:muted,fontSize:10},
  card:{backgroundColor:"#FFFFFF",borderRadius:17,padding:16,borderWidth:1,borderColor:"#EAECF2",marginBottom:23},fieldLabel:{color:"#4B5565",fontSize:9,fontWeight:"800",letterSpacing:1,marginBottom:7,marginTop:7},required:{color:"#E05A67"},
  input:{borderWidth:1,borderColor:"#E6E9F0",backgroundColor:"#FBFCFE",borderRadius:10,paddingHorizontal:12,paddingVertical:11,fontSize:13,color:ink,marginBottom:8},multiline:{minHeight:66,textAlignVertical:"top"},
  languageRow:{flexDirection:"row",gap:8,marginTop:2,marginBottom:5},language:{paddingHorizontal:13,paddingVertical:8,borderRadius:20,borderWidth:1,borderColor:"#E5E7EF"},languageActive:{backgroundColor:"#F0EEFF",borderColor:purple},
  languageText:{color:muted,fontSize:11,fontWeight:"600"},languageTextActive:{color:purple},channels:{flexDirection:"row",flexWrap:"wrap",gap:9,marginBottom:20},
  channel:{width:"48%",backgroundColor:"#FFFFFF",borderWidth:1,borderColor:"#E7EAF0",borderRadius:13,padding:12,flexDirection:"row",alignItems:"center",gap:7},channelActive:{borderColor:"#B9B1FF",backgroundColor:"#F8F7FF"},
  channelText:{color:"#626C7D",fontSize:11,fontWeight:"700",flex:1},channelTextActive:{color:ink},generate:{backgroundColor:purple,borderRadius:14,padding:16,flexDirection:"row",alignItems:"center",justifyContent:"center",gap:10,shadowColor:purple,shadowOpacity:0.2,shadowRadius:10,elevation:3},
  generateText:{color:"#FFFFFF",fontSize:14,fontWeight:"800",flex:1,textAlign:"center"},resultCard:{backgroundColor:"#FFFFFF",borderRadius:17,padding:16,marginTop:17,borderWidth:1,borderColor:"#E5E1FF"},
  resultHeader:{flexDirection:"row",justifyContent:"space-between",alignItems:"center",marginBottom:13},resultEyebrow:{color:purple,fontSize:9,fontWeight:"800",letterSpacing:1},resultTitle:{color:ink,fontSize:17,fontWeight:"800",marginTop:3},
  resultCaption:{color:"#354052",fontSize:13,lineHeight:21},resultNote:{color:muted,fontSize:10,marginTop:12},copyButton:{flexDirection:"row",gap:7,alignItems:"center",marginTop:13,paddingTop:12,borderTopWidth:1,borderColor:"#EEF0F4"},copyText:{color:purple,fontWeight:"800",fontSize:12},footer:{textAlign:"center",color:"#9AA2AF",fontSize:10,marginTop:25}
});
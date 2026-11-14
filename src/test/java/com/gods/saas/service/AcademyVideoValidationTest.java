package com.gods.saas.service;
import com.gods.saas.service.impl.CloudinaryStorageService;
import com.gods.saas.service.impl.ShowcaseUploadRateLimitService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AcademyVideoValidationTest {
 private CloudinaryStorageService storage() { return new CloudinaryStorageService("test","test","test",mock(ShowcaseUploadRateLimitService.class)); }
 @Test void rejectsEmptyOrDisguisedMp4WithoutUploading() {
   assertThrows(IllegalArgumentException.class, () -> storage().uploadAcademyVideo("lesson",new MockMultipartFile("video","empty.mp4","video/mp4",new byte[0])));
   assertThrows(IllegalArgumentException.class, () -> storage().uploadAcademyVideo("lesson",new MockMultipartFile("video","fake.mp4","video/mp4","not a video".getBytes())));
 }
 @Test void rejectsVideosAboveAcademyLimit() {
   var file=mock(MultipartFile.class);when(file.isEmpty()).thenReturn(false);when(file.getSize()).thenReturn(150L*1024*1024+1);
   assertThrows(IllegalArgumentException.class, () -> storage().uploadAcademyVideo("lesson",file));
 }
 @Test void academyAcceptsLargeSizesBeforeCheckingVideoContent() throws Exception {
   for (long size : new long[]{96L*1024*1024, 114L*1024*1024, 150L*1024*1024}) {
     var file=mock(MultipartFile.class);
     when(file.isEmpty()).thenReturn(false); when(file.getSize()).thenReturn(size);
     when(file.getContentType()).thenReturn("video/mp4"); when(file.getOriginalFilename()).thenReturn("tutorial.mp4");
     when(file.getInputStream()).thenReturn(new java.io.ByteArrayInputStream(new byte[16]));
     var error=assertThrows(IllegalArgumentException.class, () -> storage().uploadAcademyVideo("lesson",file));
     assertTrue(error.getMessage().contains("video válido"), error.getMessage());
   }
 }
 @Test void onlyMp4IsAcceptedForCrossPlatformPlayback() {
   assertThrows(IllegalArgumentException.class, () -> storage().uploadAcademyVideo("lesson",new MockMultipartFile("video","demo.webm","video/webm",new byte[]{0x1A,0x45,(byte)0xDF,(byte)0xA3})));
 }
 @Test void uploadTicketIsBoundToLessonVersionPlatformAndExpiration() {
   var storage=storage();
   var ticket=storage.academyVideoTicket("lesson",2,"mobile");
   String publicId=String.valueOf(ticket.params().get("public_id"));
   long timestamp=((Number)ticket.params().get("timestamp")).longValue();
   assertDoesNotThrow(() -> storage.verifyAcademyVideoTicket("lesson",2,"mobile",publicId,timestamp,ticket.signature()));
   assertThrows(IllegalArgumentException.class,() -> storage.verifyAcademyVideoTicket("other",2,"mobile",publicId,timestamp,ticket.signature()));
   assertThrows(IllegalArgumentException.class,() -> storage.verifyAcademyVideoTicket("lesson",3,"mobile",publicId,timestamp,ticket.signature()));
   assertThrows(IllegalArgumentException.class,() -> storage.verifyAcademyVideoTicket("lesson",2,"web",publicId,timestamp,ticket.signature()));
   assertThrows(IllegalArgumentException.class,() -> storage.verifyAcademyVideoTicket("lesson",2,"mobile",publicId,timestamp,"tampered"));
   assertThrows(IllegalArgumentException.class,() -> storage.verifyAcademyVideoTicket("lesson",2,"mobile",publicId,timestamp-3601,ticket.signature()));
 }
}
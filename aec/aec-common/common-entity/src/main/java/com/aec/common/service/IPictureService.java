package com.aec.common.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.common.pojo.entity.Picture;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;

public interface IPictureService extends IService<Picture>  {
	/**
	 * 上传图片到本地
	 * @param src image，base64
	 * @param filePath 保存到本地路径
	 * @return 
	 * @throws IOException 
	 */
	Picture uploadPicture(String src, String filePath,String pictureid) throws IOException;
	public Picture downloadPicture(String urlstr,String path,String pictureid) throws Exception;
	public void downloadPictureResponse(String pictureid,String defaultImage,OutputStream os ) throws IOException ;
	public Picture downloadPicturelocal(String pictureid, String filePath, String ftpPath) throws Exception ;
	public Picture downloadPictureMaterial(String pictureid, String filePath, String ftpPath) throws Exception;
	public Picture uploadPicture(InputStream dataInputStream, String sourcePath, String destinationPath, String imageName, String pictureid) throws IOException;
    void removePicture(String pkgimage);

    /**
     * 幂等补齐本地磁盘缺失的图片文件。
     * 遍历 t_picture 中 location 非空、url 为 http 的记录，若其对应的本地文件缺失，
     * 则从 url 重新下载并按 location 的 objectName 落盘（文件名与 DB 记录保持一致，不改 DB）。
     * 已存在的文件跳过；可按 location 前缀和 limit 缩小范围，供历史回填与新店铺自愈复用。
     *
     * @param locationPrefix location 前缀过滤（如 localdisk/amz/photos/productImg/），可空
     * @param limit          本次最多处理记录数，<=0 表示不限
     * @return 统计：scanned/existed/downloaded/failed/skippedNoUrl
     */
    Map<String, Object> backfillMissingFiles(String locationPrefix, int limit);
}

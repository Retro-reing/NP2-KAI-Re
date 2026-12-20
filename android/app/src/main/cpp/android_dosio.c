#include <compiler.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <dirent.h>
#include <strings.h>
#include <time.h>
#include <unistd.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <dosio.h>

static OEMCHAR curpath[MAX_PATH] = OEMTEXT("./");
static OEMCHAR* curfilep = curpath + 2;

static void normalize_slashes(char* dst, const char* src, size_t maxsz)
{
	if (!dst || maxsz == 0)
		return;
	if (!src)
	{
		dst[0] = '\0';
		return;
	}
	size_t i = 0;
	for (; src[i] != '\0' && i + 1 < maxsz; ++i)
	{
		dst[i] = (src[i] == '\\') ? '/' : src[i];
	}
	dst[i] = '\0';
}

static int resolve_path_ci(const OEMCHAR* path, char* out, size_t outsz)
{
	if (!path || !path[0] || !out || outsz == 0)
	{
		if (out && outsz > 0) out[0] = '\0';
		return 0;
	}

	normalize_slashes(out, path, outsz);
	if (access(out, F_OK) == 0)
	{
		return 1;
	}

	const char* slash = strrchr(out, '/');
	char dirbuf[MAX_PATH];
	const char* base = NULL;
	if (slash)
	{
		size_t dlen = (size_t)(slash - out);
		if (dlen == 0)
		{
			milstr_ncpy(dirbuf, "/", sizeof(dirbuf));
		}
		else
		{
			if (dlen >= sizeof(dirbuf)) dlen = sizeof(dirbuf) - 1;
			memcpy(dirbuf, out, dlen);
			dirbuf[dlen] = '\0';
		}
		base = slash + 1;
	}
	else
	{
		milstr_ncpy(dirbuf, ".", sizeof(dirbuf));
		base = out;
	}

	if (!base[0])
		return 0;

	DIR* d = opendir(dirbuf);
	if (!d)
		return 0;

	int found = 0;
	struct dirent* ent;
	while ((ent = readdir(d)) != NULL)
	{
		if (strcasecmp(ent->d_name, base) == 0)
		{
			char joined[MAX_PATH];
			if (strcmp(dirbuf, "/") == 0)
			{
				snprintf(joined, sizeof(joined), "/%s", ent->d_name);
			}
			else
			{
				snprintf(joined, sizeof(joined), "%s/%s", dirbuf, ent->d_name);
			}
			milstr_ncpy(out, joined, (UINT)outsz);
			found = 1;
			break;
		}
	}
	closedir(d);
	return found;
}

void dosio_init(void)
{
}

void dosio_term(void)
{
}

FILEH file_open(const OEMCHAR* path)
{
	char resolved[MAX_PATH];
	resolve_path_ci(path, resolved, sizeof(resolved));
	FILE* fp = fopen(resolved, "rb+");
	return (FILEH)fp;
}

FILEH file_open_rb(const OEMCHAR* path)
{
	char resolved[MAX_PATH];
	resolve_path_ci(path, resolved, sizeof(resolved));
	FILE* fp = fopen(resolved, "rb");
	return (FILEH)fp;
}

FILEH file_create(const OEMCHAR* path)
{
	char norm[MAX_PATH];
	normalize_slashes(norm, path, sizeof(norm));
	FILE* fp = fopen(norm, "wb+");
	return (FILEH)fp;
}

FILEPOS file_seek(FILEH handle, FILEPOS pointer, int method)
{
	FILE* fp = (FILE*)handle;
	int whence = SEEK_SET;
	if (!fp) return -1;
	switch (method)
	{
	case FSEEK_SET: whence = SEEK_SET; break;
	case FSEEK_CUR: whence = SEEK_CUR; break;
	case FSEEK_END: whence = SEEK_END; break;
	default: whence = method; break;
	}
	if (fseeko(fp, (off_t)pointer, whence) != 0)
		return -1;
	return (FILEPOS)ftello(fp);
}

UINT file_read(FILEH handle, void* data, UINT length)
{
	FILE* fp = (FILE*)handle;
	if (!fp || !data || length == 0) return 0;
	return (UINT)fread(data, 1, length, fp);
}

UINT file_write(FILEH handle, const void* data, UINT length)
{
	FILE* fp = (FILE*)handle;
	if (!fp || !data || length == 0) return 0;
	return (UINT)fwrite(data, 1, length, fp);
}

short file_close(FILEH handle)
{
	FILE* fp = (FILE*)handle;
	if (fp)
		fclose(fp);
	return 0;
}

FILELEN file_getsize(FILEH handle)
{
	FILE* fp = (FILE*)handle;
	struct stat sb;
	if (!fp) return 0;
	if (fstat(fileno(fp), &sb) == 0)
		return (FILELEN)sb.st_size;
	return 0;
}

static BRESULT cnv_sttime(const time_t* t, DOSDATE* dosdate, DOSTIME* dostime)
{
	struct tm tmbuf;
	struct tm* ftime = localtime_r(t, &tmbuf);
	if (!ftime)
		return FAILURE;
	if (dosdate)
	{
		dosdate->year = (UINT16)(ftime->tm_year + 1900);
		dosdate->month = (UINT8)(ftime->tm_mon + 1);
		dosdate->day = (UINT8)ftime->tm_mday;
	}
	if (dostime)
	{
		dostime->hour = (UINT8)ftime->tm_hour;
		dostime->minute = (UINT8)ftime->tm_min;
		dostime->second = (UINT8)ftime->tm_sec;
	}
	return SUCCESS;
}

short file_getdatetime(FILEH handle, DOSDATE* dosdate, DOSTIME* dostime)
{
	FILE* fp = (FILE*)handle;
	struct stat sb;
	if (!fp) return -1;
	if (fstat(fileno(fp), &sb) == 0)
	{
		if (cnv_sttime(&sb.st_mtime, dosdate, dostime) == SUCCESS)
			return 0;
	}
	return -1;
}

short file_delete(const OEMCHAR* path)
{
	char resolved[MAX_PATH];
	resolve_path_ci(path, resolved, sizeof(resolved));
	return (short)unlink(resolved);
}

short file_attr(const OEMCHAR* path)
{
	char resolved[MAX_PATH];
	struct stat sb;
	resolve_path_ci(path, resolved, sizeof(resolved));
	if (stat(resolved, &sb) != 0)
		return -1;

	short attr = 0;
	if (S_ISDIR(sb.st_mode))
		attr |= FILEATTR_DIRECTORY;
	if (!(sb.st_mode & S_IWUSR))
		attr |= FILEATTR_READONLY;
	return attr;
}

short file_rename(const OEMCHAR* existpath, const OEMCHAR* newpath)
{
	char r_old[MAX_PATH];
	char n_new[MAX_PATH];
	resolve_path_ci(existpath, r_old, sizeof(r_old));
	normalize_slashes(n_new, newpath, sizeof(n_new));
	return (short)rename(r_old, n_new);
}

short file_dircreate(const OEMCHAR* path)
{
	char norm[MAX_PATH];
	normalize_slashes(norm, path, sizeof(norm));
	return (short)mkdir(norm, 0777);
}

short file_dirdelete(const OEMCHAR* path)
{
	char norm[MAX_PATH];
	normalize_slashes(norm, path, sizeof(norm));
	return (short)rmdir(norm);
}

/* カレントファイル操作 */
void file_setcd(const OEMCHAR* exepath)
{
	file_cpyname(curpath, exepath, sizeof(curpath));
	curfilep = file_getname(curpath);
	*curfilep = '\0';
}

OEMCHAR* file_getcd(const OEMCHAR* path)
{
	file_cpyname(curfilep, path, NELEMENTS(curpath) - (UINT)(curfilep - curpath));
	return curpath;
}

FILEH file_open_c(const OEMCHAR* path)
{
	file_cpyname(curfilep, path, NELEMENTS(curpath) - (UINT)(curfilep - curpath));
	return file_open(curpath);
}

FILEH file_open_rb_c(const OEMCHAR* path)
{
	file_cpyname(curfilep, path, NELEMENTS(curpath) - (UINT)(curfilep - curpath));
	return file_open_rb(curpath);
}

FILEH file_create_c(const OEMCHAR* path)
{
	file_cpyname(curfilep, path, NELEMENTS(curpath) - (UINT)(curfilep - curpath));
	return file_create(curpath);
}

short file_delete_c(const OEMCHAR* path)
{
	file_cpyname(curfilep, path, NELEMENTS(curpath) - (UINT)(curfilep - curpath));
	return file_delete(curpath);
}

short file_attr_c(const OEMCHAR* path)
{
	file_cpyname(curfilep, path, NELEMENTS(curpath) - (UINT)(curfilep - curpath));
	return file_attr(curpath);
}

FLISTH file_list1st(const OEMCHAR* dir, FLINFO* fli)
{
	FLISTH ret = (FLISTH)malloc(sizeof(_FLISTH));
	if (!ret) return FLISTH_INVALID;

	normalize_slashes(ret->path, dir, sizeof(ret->path));
	file_setseparator(ret->path, sizeof(ret->path));

	DIR* d = opendir(ret->path);
	if (!d)
	{
		free(ret);
		return FLISTH_INVALID;
	}
	ret->hdl = (void*)d;

	if (file_listnext(ret, fli) == SUCCESS)
		return ret;

	closedir(d);
	free(ret);
	return FLISTH_INVALID;
}

BRESULT file_listnext(FLISTH hdl, FLINFO* fli)
{
	struct dirent* de;
	struct stat sb;
	OEMCHAR buf[MAX_PATH];

	if (!hdl || !hdl->hdl)
		return FAILURE;

	while ((de = readdir((DIR*)hdl->hdl)) != NULL)
	{
		if (strcmp(de->d_name, ".") == 0 || strcmp(de->d_name, "..") == 0)
			continue;

		if (fli)
		{
			memset(fli, 0, sizeof(*fli));
			fli->caps = FLICAPS_ATTR;
			milstr_ncpy(buf, hdl->path, sizeof(buf));
			milstr_ncat(buf, de->d_name, sizeof(buf));
			if (stat(buf, &sb) == 0)
			{
				fli->caps |= FLICAPS_SIZE;
				fli->size = (UINT32)sb.st_size;
				if (S_ISDIR(sb.st_mode))
					fli->attr |= FILEATTR_DIRECTORY;
				if (!(sb.st_mode & S_IWUSR))
					fli->attr |= FILEATTR_READONLY;
				if (cnv_sttime(&sb.st_mtime, &fli->date, &fli->time) == SUCCESS)
					fli->caps |= FLICAPS_DATE | FLICAPS_TIME;
			}
			milstr_ncpy(fli->path, de->d_name, sizeof(fli->path));
		}
		return SUCCESS;
	}
	return FAILURE;
}

void file_listclose(FLISTH hdl)
{
	if (hdl)
	{
		if (hdl->hdl)
			closedir((DIR*)hdl->hdl);
		free(hdl);
	}
}

void file_catname(OEMCHAR* path, const OEMCHAR* name, int maxlen)
{
	int csize;

	while (maxlen > 0)
	{
		if (*path == '\0')
			break;
		path++;
		maxlen--;
	}
	file_cpyname(path, name, maxlen);
	while ((csize = milstr_charsize(path)) != 0)
	{
		if ((csize == 1) && (*path == OEMPATHDIVC))
		{
			*path = OEMPATHDIVC;
		}
		path += csize;
	}
}

OEMCHAR* file_getname(const OEMCHAR* path)
{
	const OEMCHAR* ret = path;
	int csize;

	while ((csize = milstr_charsize(path)) != 0)
	{
		if ((csize == 1) && (*path == OEMPATHDIVC || *path == '\\'))
		{
			ret = path + 1;
		}
		path += csize;
	}
	return (OEMCHAR*)ret;
}

void file_cutname(OEMCHAR* path)
{
	OEMCHAR* p = file_getname(path);
	*p = '\0';
}

OEMCHAR* file_getext(const OEMCHAR* path)
{
	const OEMCHAR* p = file_getname(path);
	const OEMCHAR* q = NULL;

	while (*p != '\0')
	{
		if (*p == '.')
			q = p + 1;
		p++;
	}
	if (q == NULL)
		q = p;
	return (OEMCHAR*)q;
}

void file_cutext(OEMCHAR* path)
{
	OEMCHAR* p = file_getname(path);
	OEMCHAR* q = NULL;

	while (*p != '\0')
	{
		if (*p == '.')
			q = p;
		p++;
	}
	if (q != NULL)
		*q = '\0';
}

void file_cutseparator(OEMCHAR* path)
{
	int pos = (int)strlen(path) - 1;
	if ((pos > 0) &&
		(path[pos] == OEMPATHDIVC || path[pos] == '\\') &&
		((pos != 1) || (path[0] != '.')))
	{
		path[pos] = '\0';
	}
}

void file_setseparator(OEMCHAR* path, int maxlen)
{
	int pos = (int)OEMSTRNLEN(path, maxlen);
	if ((pos) && (path[pos - 1] != OEMPATHDIVC) && (path[pos - 1] != '\\') && ((pos + 2) < maxlen))
	{
		path[pos++] = OEMPATHDIVC;
		path[pos] = '\0';
	}
}
